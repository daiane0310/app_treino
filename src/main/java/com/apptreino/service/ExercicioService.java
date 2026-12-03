package com.apptreino.service;

import com.apptreino.dto.ExercicioCreateRequest;
import com.apptreino.dto.ExercicioResponse;
import com.apptreino.dto.ExercicioUpdateRequest;
import com.apptreino.model.Exercicio;
import com.apptreino.model.TipoUsuario;
import com.apptreino.model.Usuario;
import com.apptreino.repository.ExercicioRepository;
import com.apptreino.repository.UsuarioRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.NoSuchElementException;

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
    public List<ExercicioResponse> listarExerciciosAtivos() {
        return exercicioRepository.findAllByAtivoTrueOrderByNomeAscIdAsc()
                .stream()
                .map(ExercicioResponse::new)
                .toList();
    }

    @Transactional
    public ExercicioResponse criarExercicio(ExercicioCreateRequest request, Authentication authentication) {
        validarAdministrador(authentication);
        validarNome(request.getNome());

        String nome = request.getNome().trim();
        if (exercicioRepository.existsByNomeIgnoreCase(nome)) {
            throw new IllegalStateException("Já existe um exercício com este nome");
        }

        Exercicio exercicio = new Exercicio(nome, validarDescricao(request.getDescricao()), request.isAtivo());
        return new ExercicioResponse(exercicioRepository.save(exercicio));
    }

    @Transactional
    public ExercicioResponse atualizarExercicio(
            Long exercicioId,
            ExercicioUpdateRequest request,
            Authentication authentication
    ) {
        validarAdministrador(authentication);

        Exercicio exercicio = exercicioRepository.findById(exercicioId)
                .orElseThrow(() -> new NoSuchElementException("Exercício não encontrado"));

        validarNome(request == null ? null : request.getNome());
        String nome = request.getNome().trim();

        if (exercicioRepository.existsByNomeIgnoreCaseAndIdNot(nome, exercicioId)) {
            throw new IllegalStateException("Já existe um exercício com este nome");
        }

        exercicio.atualizar(nome, validarDescricao(request.getDescricao()), request.isAtivo());
        return new ExercicioResponse(exercicioRepository.saveAndFlush(exercicio));
    }

    private void validarAdministrador(Authentication authentication) {
        Usuario solicitante = usuarioRepository.findByEmail(authentication.getName())
                .orElseThrow(() -> new NoSuchElementException(
                        "Usuário autenticado não encontrado"
                ));

        if (solicitante.getTipo() != TipoUsuario.ADMIN) {
            throw new AccessDeniedException("Somente administradores podem alterar o catálogo");
        }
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
