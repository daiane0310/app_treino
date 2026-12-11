package com.apptreino.service;

import com.apptreino.dto.TreinoCreateRequest;
import com.apptreino.dto.TreinoResponse;
import com.apptreino.dto.TreinoUpdateRequest;
import com.apptreino.model.TipoUsuario;
import com.apptreino.model.Treino;
import com.apptreino.model.Usuario;
import com.apptreino.model.VinculoPersonalAluno;
import com.apptreino.repository.TreinoRepository;
import com.apptreino.repository.UsuarioRepository;
import com.apptreino.repository.VinculoPersonalAlunoRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;

@Service
public class TreinoService {

    private final JdbcTemplate jdbc;
    private final TreinoRepository treinoRepository;
    private final UsuarioRepository usuarioRepository;
    private final VinculoPersonalAlunoRepository vinculoRepository;

    public TreinoService(
            TreinoRepository treinoRepository,
            UsuarioRepository usuarioRepository,
            VinculoPersonalAlunoRepository vinculoRepository, JdbcTemplate jdbc
    ) {
        this.jdbc = jdbc;
        this.treinoRepository = treinoRepository;
        this.usuarioRepository = usuarioRepository;
        this.vinculoRepository = vinculoRepository;
    }

    @Transactional
    public TreinoResponse criarTreino(
            Long alunoId,
            TreinoCreateRequest request,
            Authentication authentication
    ) {
        validarNome(request.getNome());

        Usuario solicitante = buscarUsuarioAutenticado(authentication);
        Usuario aluno = buscarAluno(alunoId);
        VinculoPersonalAluno vinculo = vinculoRepository.bloquearVinculoAtual(alunoId)
                .orElseThrow(() -> new IllegalStateException("Aluno não possui vínculo com um personal"));

        Usuario personal = definirPersonalDoTreino(solicitante, vinculo);
        Treino treino = new Treino(
                request.getNome().trim(),
                request.getDescricao(),
                aluno,
                personal,
                request.isAtivo()
        );

        treino.atribuirPeriodo(vinculo);
        if (request.getDiasSemana() != null) treino.programarSemana(request.getDiasSemana());
        return new TreinoResponse(treinoRepository.save(treino));
    }

    @Transactional(readOnly = true)
    public List<TreinoResponse> listarTreinosDoAluno(
            Long alunoId,
            Authentication authentication
    ) {
        Usuario solicitante = buscarUsuarioAutenticado(authentication);
        buscarAluno(alunoId);

        List<Treino> treinos;

        if (solicitante.getTipo() == TipoUsuario.ADMIN) {
            treinos = treinoRepository.findAllByAlunoId(alunoId);
        } else if (solicitante.getTipo() == TipoUsuario.PERSONAL) {
            if (!vinculoRepository.temVinculoHistorico(solicitante.getId(), alunoId)) {
                throw new AccessDeniedException("Aluno não está vinculado ao personal autenticado");
            }
            var atual = vinculoRepository.findByAlunoId(alunoId);
            return treinoRepository.findAllByPersonalIdAndAlunoId(solicitante.getId(), alunoId).stream()
                    .map(t -> new TreinoResponse(t, atual.filter(t::pertenceAoPeriodo).isPresent()))
                    .toList();
        } else {
            throw new AccessDeniedException("Usuário sem permissão para consultar estes treinos");
        }

        return converterParaResponse(treinos);
    }

    @Transactional
    public TreinoResponse atualizarTreino(
            Long treinoId,
            TreinoUpdateRequest request,
            Authentication authentication
    ) {
        Usuario solicitante = buscarUsuarioAutenticado(authentication);
        Treino treino = treinoRepository.findByIdForUpdate(treinoId)
                .orElseThrow(() -> new NoSuchElementException("Treino não encontrado"));

        validarPermissaoDeEdicao(solicitante, treino);
        validarNome(request == null ? null : request.getNome());
        treino.atualizar(
                request.getNome().trim(),
                request.getDescricao(),
                request.isAtivo()
        );

        if (request.getDiasSemana() != null) treino.programarSemana(request.getDiasSemana());
        return new TreinoResponse(treinoRepository.saveAndFlush(treino));
    }

    @Transactional
    public void excluirTreino(Long treinoId, Authentication authentication) {
        Usuario solicitante = buscarUsuarioAutenticado(authentication);
        if (solicitante.getTipo() != TipoUsuario.PERSONAL) {
            throw new AccessDeniedException("Apenas o Personal pode excluir seus treinos");
        }
        // A criação de uma execução adquire o mesmo bloqueio no treino.
        Treino treino = treinoRepository.findByIdForUpdate(treinoId)
                .orElseThrow(() -> new NoSuchElementException("Treino não encontrado"));
        validarPermissaoDeEdicao(solicitante, treino);
        Boolean temHistorico = jdbc.queryForObject(
                "SELECT EXISTS (SELECT 1 FROM execucoes_treino WHERE treino_id = ?)", Boolean.class, treinoId);
        if (Boolean.TRUE.equals(temHistorico)) {
            throw new IllegalStateException("Este treino tem execuções e não pode ser excluído. Você pode inativá-lo.");
        }
        jdbc.update("""
                DELETE FROM series_prescritas WHERE treino_exercicio_id IN
                (SELECT id FROM treino_exercicios WHERE treino_id = ?)
                """, treinoId);
        jdbc.update("DELETE FROM treino_exercicios WHERE treino_id = ?", treinoId);
        treinoRepository.delete(treino);
    }

    @Transactional(readOnly = true)
    public TreinoResponse buscarTreinoPorId(Long treinoId, Authentication authentication) {
        Usuario solicitante = buscarUsuarioAutenticado(authentication);
        Treino treino = treinoRepository.findById(treinoId)
                .orElseThrow(() -> new NoSuchElementException("Treino não encontrado"));

        validarPermissaoDeConsulta(solicitante, treino);
        if (solicitante.getTipo() == TipoUsuario.PERSONAL) {
            boolean editavel = vinculoRepository.findByAlunoId(treino.getAluno().getId())
                    .filter(treino::pertenceAoPeriodo).isPresent();
            return new TreinoResponse(treino, editavel);
        }
        return new TreinoResponse(treino);
    }

    @Transactional(readOnly = true)
    public List<TreinoResponse> listarTreinosDoAlunoAutenticado(Authentication authentication) {
        Usuario aluno = buscarUsuarioAutenticado(authentication);

        if (aluno.getTipo() != TipoUsuario.ALUNO) {
            throw new AccessDeniedException("Acesso permitido somente para ALUNO");
        }

        return converterParaResponse(treinoRepository.findAllByAlunoIdAndAtivoTrue(aluno.getId()));
    }

    private Usuario buscarUsuarioAutenticado(Authentication authentication) {
        return usuarioRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new NoSuchElementException("Usuário autenticado não encontrado"));
    }

    private Usuario buscarAluno(Long alunoId) {
        Usuario aluno = usuarioRepository.findById(alunoId)
                .orElseThrow(() -> new NoSuchElementException("Aluno não encontrado"));

        if (aluno.getTipo() != TipoUsuario.ALUNO) {
            throw new IllegalArgumentException("O usuário informado deve ter tipo ALUNO");
        }

        return aluno;
    }

    private Usuario definirPersonalDoTreino(
            Usuario solicitante,
            VinculoPersonalAluno vinculo
    ) {
        if (solicitante.getTipo() == TipoUsuario.ADMIN) {
            return vinculo.getPersonal();
        }

        if (solicitante.getTipo() == TipoUsuario.PERSONAL
                && solicitante.getId().equals(vinculo.getPersonal().getId())) {
            return solicitante;
        }

        throw new AccessDeniedException("Aluno não está vinculado ao personal autenticado");
    }

    private void validarPermissaoDeEdicao(Usuario solicitante, Treino treino) {
        boolean autorizado = solicitante.getTipo() == TipoUsuario.ADMIN
                || (solicitante.getTipo() == TipoUsuario.PERSONAL
                    && solicitante.getId().equals(treino.getPersonal().getId()));
        if (!autorizado || vinculoRepository.bloquearVinculoAtual(treino.getAluno().getId())
                .filter(treino::pertenceAoPeriodo).isEmpty()) {
            throw new AccessDeniedException("A edição exige o período ativo da prescrição");
        }
    }

    private void validarPermissaoDeConsulta(Usuario solicitante, Treino treino) {
        if (solicitante.getTipo() == TipoUsuario.ADMIN) {
            return;
        }

        if (solicitante.getTipo() == TipoUsuario.PERSONAL
                && treinoRepository.podeConsultar(treino.getId(), solicitante.getId())) {
            return;
        }

        if (solicitante.getTipo() == TipoUsuario.ALUNO
                && solicitante.getId().equals(treino.getAluno().getId())) {
            return;
        }

        throw new AccessDeniedException("Usuário sem permissão para consultar este treino");
    }

    private void validarNome(String nome) {
        if (nome == null || nome.isBlank()) {
            throw new IllegalArgumentException("Nome do treino é obrigatório");
        }
    }

    private List<TreinoResponse> converterParaResponse(List<Treino> treinos) {
        return treinos.stream()
                .map(TreinoResponse::new)
                .toList();
    }
}
