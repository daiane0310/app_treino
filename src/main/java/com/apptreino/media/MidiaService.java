package com.apptreino.media;

import com.apptreino.model.StatusExecucaoTreino;
import com.apptreino.model.TipoUsuario;
import com.apptreino.repository.ExecucaoExercicioRepository;
import com.apptreino.repository.ExecucaoTreinoRepository;
import com.apptreino.repository.TreinoExercicioRepository;
import com.apptreino.repository.TreinoRepository;
import com.apptreino.repository.UsuarioRepository;
import com.apptreino.repository.VinculoPersonalAlunoRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import org.slf4j.LoggerFactory;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.UUID;

@Service
public class MidiaService {
    record Arquivo(UUID chave, String tipo, long tamanho) {}
    public record Material(Long exercicio, String tipo, long tamanho) {}
    public record Conteudo(Material material, InputStream stream) {}

    private final JdbcTemplate jdbc;
    private final MidiaStorage storage;
    private final MidiaLimpeza limpeza;
    private final UsuarioRepository usuarios;
    private final TreinoRepository treinos;
    private final TreinoExercicioRepository prescricoes;
    private final ExecucaoTreinoRepository execucoes;
    private final ExecucaoExercicioRepository itensExecutados;
    private final VinculoPersonalAlunoRepository vinculos;
    private final boolean habilitada;
    private final TransactionTemplate transacao;

    public MidiaService(JdbcTemplate jdbc, MidiaStorage storage, MidiaLimpeza limpeza,
                        UsuarioRepository usuarios, TreinoRepository treinos, TreinoExercicioRepository prescricoes,
                        ExecucaoTreinoRepository execucoes, ExecucaoExercicioRepository itensExecutados,
                        VinculoPersonalAlunoRepository vinculos, PlatformTransactionManager manager,
                        @Value("${app.media.storage:disabled}") String modo) {
        this.jdbc = jdbc;
        this.storage = storage;
        this.limpeza = limpeza;
        this.usuarios = usuarios;
        this.treinos = treinos;
        this.prescricoes = prescricoes;
        this.execucoes = execucoes;
        this.itensExecutados = itensExecutados;
        this.vinculos = vinculos;
        this.transacao = new TransactionTemplate(manager);
        this.habilitada = !"disabled".equals(modo);
    }

    @Transactional(readOnly = true)
    public List<Material> listar(Long treinoId, Authentication auth) {
        autorizarEdicao(treinoId, auth, false);
        return listar("""
                SELECT m.treino_exercicio_id AS exercicio, m.tipo, m.tamanho FROM midias_treino m
                LEFT JOIN treino_exercicios p ON p.id = m.treino_exercicio_id
                WHERE m.treino_id = ? AND (m.treino_exercicio_id IS NULL OR p.ativo)
                """, treinoId);
    }

    @Transactional(readOnly = true)
    public List<Material> listarNaExecucao(Long execucaoId, Authentication auth) {
        Long treinoId = autorizarExecucao(execucaoId, auth);
        return listar("""
                SELECT e.id AS exercicio, m.tipo, m.tamanho FROM midias_treino m
                LEFT JOIN execucoes_exercicio e
                    ON e.treino_exercicio_id = m.treino_exercicio_id AND e.execucao_treino_id = ?
                WHERE m.treino_id = ? AND (m.treino_exercicio_id IS NULL OR e.id IS NOT NULL)
                """, execucaoId, treinoId);
    }

    private List<Material> listar(String sql, Object... parametros) {
        return jdbc.query(sql, (fila, i) ->
                new Material(fila.getObject("exercicio", Long.class), fila.getString("tipo"), fila.getLong("tamanho")),
                parametros);
    }

    public void salvar(Long treinoId, Long prescricao, MultipartFile arquivo, Authentication auth) throws IOException {
        transacao.executeWithoutResult(status -> {
            autorizarEdicao(treinoId, auth, false);
            validarPrescricao(treinoId, prescricao);
        });
        if (!habilitada) throw new IOException("Armazenamento privado desabilitado");
        if (arquivo.isEmpty() || arquivo.getSize() > MidiaValidador.LIMITE_VIDEO) {
            throw new IllegalArgumentException("Selecione um arquivo de até 20 MiB");
        }

        var temporario = Files.createTempFile("kady-midia-", ".bin");
        UUID chave = UUID.randomUUID();
        try {
            arquivo.transferTo(temporario);
            String tipo = MidiaValidador.preparar(temporario);
            limpeza.reservar(chave);
            storage.gravar(chave, tipo, temporario);
            long tamanho = Files.size(temporario);
            transacao.executeWithoutResult(status -> {
                autorizarEdicao(treinoId, auth, true);
                validarPrescricao(treinoId, prescricao);
                removerRegistro(treinoId, prescricao);
                jdbc.update("""
                        INSERT INTO midias_treino(chave, treino_id, treino_exercicio_id, tipo, tamanho)
                        VALUES (?, ?, ?, ?, ?)
                        """, chave, treinoId, prescricao, tipo, tamanho);
                jdbc.update("DELETE FROM midias_pendentes_remocao WHERE chave = ?", chave);
            });
        } finally {
            try {
                Files.deleteIfExists(temporario);
            } catch (IOException exception) {
                LoggerFactory.getLogger(MidiaService.class).warn("Não foi possível remover arquivo de mídia temporário");
            }
        }
    }

    @Transactional
    public void remover(Long treinoId, Long prescricao, Authentication auth) {
        autorizarEdicao(treinoId, auth, true);
        validarPrescricao(treinoId, prescricao);
        removerRegistro(treinoId, prescricao);
    }

    private void removerRegistro(Long treinoId, Long prescricao) {
        jdbc.update("""
                DELETE FROM midias_treino WHERE treino_id = ?
                AND treino_exercicio_id IS NOT DISTINCT FROM CAST(? AS BIGINT)
                """, treinoId, prescricao);
    }

    @Transactional(readOnly = true)
    public Conteudo abrir(Long treinoId, Long prescricao, Authentication auth) throws IOException {
        autorizarEdicao(treinoId, auth, false);
        validarPrescricao(treinoId, prescricao);
        return abrirArquivo(treinoId, prescricao);
    }

    @Transactional(readOnly = true)
    public Conteudo abrirNaExecucao(Long execucaoId, Long exercicio, Authentication auth) throws IOException {
        Long treinoId = autorizarExecucao(execucaoId, auth);
        Long prescricao = null;
        if (exercicio != null) {
            prescricao = itensExecutados.findByIdAndExecucaoTreinoId(exercicio, execucaoId)
                    .orElseThrow(NoSuchElementException::new).getTreinoExercicio().getId();
        }
        return abrirArquivo(treinoId, prescricao);
    }

    private Conteudo abrirArquivo(Long treinoId, Long prescricao) throws IOException {
        var arquivo = jdbc.query("""
                SELECT chave, tipo, tamanho FROM midias_treino
                WHERE treino_id = ? AND treino_exercicio_id IS NOT DISTINCT FROM CAST(? AS BIGINT)
                """, (linha, i) -> new Arquivo(linha.getObject("chave", UUID.class),
                linha.getString("tipo"), linha.getLong("tamanho")), treinoId, prescricao)
                .stream().findFirst().orElseThrow(NoSuchElementException::new);
        return new Conteudo(new Material(prescricao, arquivo.tipo, arquivo.tamanho), storage.abrir(arquivo.chave));
    }

    private void validarPrescricao(Long treinoId, Long prescricao) {
        if (prescricao != null && prescricoes.findByIdAndTreinoIdAndAtivoTrue(prescricao, treinoId).isEmpty()) {
            throw new NoSuchElementException();
        }
    }

    private void autorizarEdicao(Long treinoId, Authentication auth, boolean lock) {
        var usuario = usuarios.findByEmail(auth.getName()).orElseThrow(() -> new AccessDeniedException("Acesso negado"));
        if (usuario.getTipo() == TipoUsuario.ALUNO) throw new AccessDeniedException("Acesso negado");
        var treino = (lock ? treinos.findByIdForUpdate(treinoId) : treinos.findById(treinoId))
                .orElseThrow(NoSuchElementException::new);
        if (!lock && usuario.getTipo() == TipoUsuario.ADMIN) return;
        boolean podeGerenciar = usuario.getTipo() == TipoUsuario.ADMIN
                || usuario.getId().equals(treino.getPersonal().getId());
        if (!podeGerenciar) throw new AccessDeniedException("Acesso negado");

        var periodo = lock ? vinculos.bloquearVinculoAtual(treino.getAluno().getId())
                : vinculos.findByAlunoId(treino.getAluno().getId());
        if (periodo.filter(treino::pertenceAoPeriodo).isEmpty()) {
            throw new AccessDeniedException("Acesso negado");
        }
    }

    private Long autorizarExecucao(Long execucaoId, Authentication auth) {
        var usuario = usuarios.findByEmail(auth.getName()).orElseThrow(() -> new AccessDeniedException("Acesso negado"));
        if (usuario.getTipo() != TipoUsuario.ALUNO) throw new AccessDeniedException("Acesso negado");
        var execucao = execucoes.findById(execucaoId).orElseThrow(NoSuchElementException::new);
        if (!usuario.getId().equals(execucao.getAluno().getId())) throw new AccessDeniedException("Acesso negado");
        if (execucao.getStatus() != StatusExecucaoTreino.EM_ANDAMENTO) throw new NoSuchElementException();
        return execucao.getTreino().getId();
    }
}
