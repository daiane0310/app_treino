package com.apptreino.service;

import com.apptreino.dto.ExercicioCreateRequest;
import com.apptreino.dto.ExercicioResponse;
import com.apptreino.dto.ExercicioUpdateRequest;
import com.apptreino.model.Exercicio;
import com.apptreino.model.TipoUsuario;
import com.apptreino.model.Usuario;
import com.apptreino.repository.ExercicioRepository;
import com.apptreino.repository.UsuarioRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

@Service
public class ExercicioService {

    private final ExercicioRepository exercicioRepository;
    private final UsuarioRepository usuarioRepository;

    public ExercicioService(
            ExercicioRepository exercicioRepository,
            UsuarioRepository usuarioRepository
    ) {
        this.exercicioRepository = exercicioRepository;
        this.usuarioRepository = usuarioRepository;
    }

    @Transactional(readOnly = true)
    public List<ExercicioResponse> listarExerciciosAtivos(Authentication authentication) {
        Usuario solicitante = buscarUsuario(authentication);
        return listar(solicitante.getTipo() == TipoUsuario.PERSONAL ? solicitante.getId() : null, true);
    }

    @Transactional(readOnly = true)
    public List<ExercicioResponse> listarParaPersonal(Authentication authentication) {
        return listar(exigirPerfil(authentication, TipoUsuario.PERSONAL).getId(), null);
    }

    private List<ExercicioResponse> listar(Long personalId, Boolean ativo) {
        return exercicioRepository.listarCatalogo(personalId, ativo)
                .stream().map(ExercicioResponse::new).toList();
    }

    @Transactional
    public ExercicioResponse criarExercicio(ExercicioCreateRequest request, Authentication authentication) {
        exigirPerfil(authentication, TipoUsuario.ADMIN);
        return criar(request, null);
    }

    @Transactional
    public ExercicioResponse criarExercicioProprio(ExercicioCreateRequest request, Authentication authentication) {
        return criar(request, exigirPerfil(authentication, TipoUsuario.PERSONAL).getId());
    }

    private ExercicioResponse criar(ExercicioCreateRequest request, Long personalId) {
        validarNome(request.getNome());
        String nome = request.getNome().trim();
        if (exercicioRepository.existsByNomeIgnoreCaseAndPersonalId(nome, personalId)) {
            throw nomeDuplicado();
        }
        return salvar(new Exercicio(nome, validarDescricao(request.getDescricao()), request.isAtivo(), personalId));
    }

    @Transactional
    public ExercicioResponse atualizarExercicio(Long id, ExercicioUpdateRequest request, Authentication authentication) {
        exigirPerfil(authentication, TipoUsuario.ADMIN);
        return atualizar(id, request, null);
    }

    @Transactional
    public ExercicioResponse atualizarExercicioProprio(Long id, ExercicioUpdateRequest request, Authentication authentication) {
        return atualizar(id, request, exigirPerfil(authentication, TipoUsuario.PERSONAL).getId());
    }

    private ExercicioResponse atualizar(Long id, ExercicioUpdateRequest request, Long personalId) {
        Exercicio exercicio = exercicioRepository.findById(id)
                .filter(item -> Objects.equals(item.getPersonalId(), personalId))
                .orElseThrow(() -> new NoSuchElementException("Exercício não encontrado neste catálogo"));

        validarNome(request == null ? null : request.getNome());
        String nome = request.getNome().trim();
        if (exercicioRepository.existsByNomeIgnoreCaseAndPersonalIdAndIdNot(nome, personalId, id)) {
            throw nomeDuplicado();
        }

        exercicio.atualizar(nome, validarDescricao(request.getDescricao()), request.isAtivo());
        return salvar(exercicio);
    }

    private ExercicioResponse salvar(Exercicio exercicio) {
        try {
            return new ExercicioResponse(exercicioRepository.saveAndFlush(exercicio));
        } catch (DataIntegrityViolationException exception) {
            for (Throwable causa = exception; causa != null; causa = causa.getCause()) {
                if (causa instanceof ConstraintViolationException violacao
                        && "exercicios_personal_nome_unico".equals(violacao.getConstraintName())) {
                    throw nomeDuplicado();
                }
            }
            throw exception;
        }
    }

    private IllegalStateException nomeDuplicado() {
        return new IllegalStateException("Já existe um exercício com este nome neste catálogo");
    }

    private Usuario buscarUsuario(Authentication authentication) {
        return usuarioRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new NoSuchElementException("Usuário autenticado não encontrado"));
    }

    private Usuario exigirPerfil(Authentication authentication, TipoUsuario perfil) {
        Usuario solicitante = buscarUsuario(authentication);
        if (solicitante.getTipo() != perfil) {
            throw new AccessDeniedException("Usuário sem permissão para alterar este catálogo");
        }
        return solicitante;
    }

    private String validarDescricao(String descricao) {
        if (descricao != null && descricao.indexOf(0) >= 0) {
            throw new IllegalArgumentException("Descrição do exercício inválida");
        }
        return descricao;
    }

    private void validarNome(String nome) {
        if (nome == null || nome.isBlank()) {
            throw new IllegalArgumentException("Nome do exercício é obrigatório");
        }
        if (nome.trim().length() > 255 || nome.indexOf(0) >= 0) {
            throw new IllegalArgumentException("Informe um nome de exercício válido de até 255 caracteres");
        }
    }
}
