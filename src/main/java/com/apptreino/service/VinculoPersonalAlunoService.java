package com.apptreino.service;

import com.apptreino.dto.AlunoResumoResponse;
import com.apptreino.model.TipoUsuario;
import com.apptreino.model.Usuario;
import com.apptreino.model.VinculoPersonalAluno;
import com.apptreino.repository.UsuarioRepository;
import org.springframework.jdbc.core.JdbcTemplate;
import java.time.Instant;
import com.apptreino.repository.VinculoPersonalAlunoRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.SQLException;
import java.util.NoSuchElementException;
import java.util.List;

@Service
public class VinculoPersonalAlunoService {

    private final UsuarioRepository usuarioRepository;
    private final VinculoPersonalAlunoRepository vinculoRepository;

    private final JdbcTemplate jdbc;

    public VinculoPersonalAlunoService(
            UsuarioRepository usuarioRepository,
            VinculoPersonalAlunoRepository vinculoRepository, JdbcTemplate jdbc
    ) {
        this.usuarioRepository = usuarioRepository;
        this.vinculoRepository = vinculoRepository;
        this.jdbc = jdbc;
    }

    @Transactional
    public VinculoPersonalAluno criarVinculo(
            Long personalId,
            Long alunoId,
            Authentication authentication
    ) {
        Usuario solicitante = buscarAdmin(authentication);
        Usuario aluno = buscarAlunoComLock(alunoId);
        Usuario personal = buscarPersonal(personalId);

        if (vinculoRepository.existsByAlunoId(alunoId)) {
            throw new IllegalStateException("Aluno já possui vínculo com um personal");
        }

        try {
            return vinculoRepository.saveAndFlush(new VinculoPersonalAluno(personal, aluno, instanteSeguro(alunoId), solicitante));
        } catch (DataIntegrityViolationException exception) {
            if (exception.getMostSpecificCause() instanceof SQLException sql && "23505".equals(sql.getSQLState())) {
                throw new IllegalStateException("Aluno já possui vínculo com um personal", exception);
            }
            throw exception;
        }
    }

    public enum Operacao { ENCERRAMENTO, TRANSFERENCIA, CORRECAO }

    @Transactional
    public void modificar(Long id, Operacao operacao, Long novoPersonalId, String motivo, Authentication auth) {
        Usuario admin = buscarAdmin(auth);
        VinculoPersonalAluno selecionado = vinculoRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Vínculo não encontrado"));
        Usuario aluno = buscarAlunoComLock(selecionado.getAluno().getId());
        VinculoPersonalAluno atual = vinculoRepository.bloquearParaEncerrar(aluno.getId())
                .filter(v -> v.getId().equals(id))
                .orElseThrow(() -> new IllegalStateException("Vínculo já foi alterado ou encerrado"));

        if (operacao == null || motivo == null || motivo.isBlank() || motivo.strip().length() > 500) {
            throw new IllegalArgumentException("Informe uma operação e um motivo de até 500 caracteres");
        }
        Usuario destino = null;
        if (operacao == Operacao.ENCERRAMENTO) {
            if (novoPersonalId != null) throw new IllegalArgumentException("Encerramento não recebe um novo personal");
        } else {
            destino = buscarPersonal(novoPersonalId);
            if (destino.getId().equals(atual.getPersonal().getId())) {
                throw new IllegalArgumentException("Selecione outro personal");
            }
        }
        if (operacao == Operacao.CORRECAO && temHistorico(atual)) {
            throw new IllegalStateException("A correção deste vínculo exige revisão porque já existem treinos ou histórico");
        }

        Instant instante = instanteSeguro(aluno.getId());
        atual.encerrar(instante, admin, operacao.name(), motivo.strip());
        vinculoRepository.saveAndFlush(atual);
        if (destino != null) {
            vinculoRepository.saveAndFlush(new VinculoPersonalAluno(destino, aluno, instante, admin));
        }
    }

    private boolean temHistorico(VinculoPersonalAluno vinculo) {
        return Boolean.TRUE.equals(jdbc.queryForObject("""
                SELECT EXISTS (SELECT 1 FROM treinos
                    WHERE aluno_id = ? AND personal_id = ? AND (vinculo_periodo_id = ? OR vinculo_periodo_id IS NULL))
                """, Boolean.class, vinculo.getAluno().getId(), vinculo.getPersonal().getId(), vinculo.getId()));
    }

    private Instant instanteSeguro(Long alunoId) {
        Instant agora = Instant.now();
        java.time.OffsetDateTime ultimoFim = jdbc.queryForObject(
                "SELECT max(encerrado_em) FROM vinculos_personal_aluno WHERE aluno_id = ?",
                java.time.OffsetDateTime.class, alunoId);
        if (ultimoFim != null && agora.isBefore(ultimoFim.toInstant())) {
            throw new IllegalStateException("Relógio indisponível para registrar o período com segurança");
        }
        return agora;

    }

    private Usuario buscarAdmin(Authentication auth) {
        Usuario usuario = usuarioRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new NoSuchElementException("Usuário autenticado não encontrado"));
        if (usuario.getTipo() != TipoUsuario.ADMIN) {
            throw new AccessDeniedException("Somente administradores podem gerenciar vínculos");
        }
        return usuario;
    }

    private Usuario buscarAlunoComLock(Long id) {
        Usuario usuario = usuarioRepository.findByIdForVinculo(id)
                .orElseThrow(() -> new NoSuchElementException("Aluno não encontrado"));
        if (usuario.getTipo() != TipoUsuario.ALUNO) throw new IllegalArgumentException("Perfil de aluno inválido");
        return usuario;
    }

    private Usuario buscarPersonal(Long id) {
        if (id == null) throw new IllegalArgumentException("Selecione um personal");
        Usuario usuario = usuarioRepository.findById(id)
                .orElseThrow(() -> new NoSuchElementException("Personal não encontrado"));
        if (usuario.getTipo() != TipoUsuario.PERSONAL) throw new IllegalArgumentException("Perfil de personal inválido");
        return usuario;
    }

    public record AlunoHistorico(Long id, String nome) {}

    @Transactional(readOnly = true)
    public List<AlunoHistorico> listarAntigosAlunos(Authentication auth) {
        Usuario personal = usuarioRepository.findByEmail(auth.getName())
                .orElseThrow(() -> new NoSuchElementException("Personal não encontrado"));
        if (personal.getTipo() != TipoUsuario.PERSONAL) throw new AccessDeniedException("Acesso permitido somente para PERSONAL");
        return vinculoRepository.listarAntigosAlunos(personal.getId()).stream()
                .map(aluno -> new AlunoHistorico(aluno.getId(), aluno.getNome())).toList();
    }

    @Transactional(readOnly = true)
    public List<AlunoResumoResponse> listarAlunosDoPersonalAutenticado(
            Authentication authentication
    ) {
        Usuario personal = usuarioRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new NoSuchElementException("Usuário autenticado não encontrado"));

        if (personal.getTipo() != TipoUsuario.PERSONAL) {
            throw new AccessDeniedException("Acesso permitido somente para PERSONAL");
        }

        return vinculoRepository.findAllByPersonalId(personal.getId())
                .stream()
                .map(vinculo -> new AlunoResumoResponse(vinculo.getAluno()))
                .toList();
    }
}
