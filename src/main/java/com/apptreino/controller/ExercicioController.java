package com.apptreino.controller;

import com.apptreino.dto.ExercicioCreateRequest;
import com.apptreino.dto.ExercicioResponse;
import com.apptreino.dto.ExercicioUpdateRequest;
import com.apptreino.service.ExercicioService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@RestController
public class ExercicioController {

    private final ExercicioService exercicioService;

    public ExercicioController(ExercicioService exercicioService) {
        this.exercicioService = exercicioService;
    }

    @GetMapping("/exercicios")
    public ResponseEntity<List<ExercicioResponse>> listarExerciciosAtivos(Authentication authentication) {
        return ResponseEntity.ok(exercicioService.listarExerciciosAtivos(authentication));
    }

    @PostMapping("/exercicios")
    public ResponseEntity<ExercicioResponse> criarExercicio(
            @RequestBody ExercicioCreateRequest request, Authentication authentication
    ) {
        ExercicioResponse exercicio = exercicioService.criarExercicio(request, authentication);
        return ResponseEntity.status(HttpStatus.CREATED).body(exercicio);
    }

    @PutMapping("/exercicios/{exercicioId}")
    public ResponseEntity<ExercicioResponse> atualizarExercicio(
            @PathVariable Long exercicioId,
            @RequestBody ExercicioUpdateRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                exercicioService.atualizarExercicio(exercicioId, request, authentication)
        );
    }

    @GetMapping("/personais/me/exercicios")
    public List<ExercicioResponse> listarParaPersonal(Authentication authentication) {
        return exercicioService.listarParaPersonal(authentication);
    }

    @PostMapping("/personais/me/exercicios")
    public ResponseEntity<ExercicioResponse> criarExercicioProprio(
            @RequestBody ExercicioCreateRequest request, Authentication authentication) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(exercicioService.criarExercicioProprio(request, authentication));
    }

    @PutMapping("/personais/me/exercicios/{id}")
    public ExercicioResponse atualizarExercicioProprio(
            @PathVariable Long id, @RequestBody ExercicioUpdateRequest request, Authentication authentication) {
        return exercicioService.atualizarExercicioProprio(id, request, authentication);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> tratarCorpoInvalido() {
        return respostaErro(HttpStatus.BAD_REQUEST, "Envie os dados do exercício em JSON válido");
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<Map<String, String>> tratarNaoEncontrado(NoSuchElementException exception) {
        return respostaErro(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> tratarRequisicaoInvalida(
            IllegalArgumentException exception
    ) {
        return respostaErro(HttpStatus.BAD_REQUEST, exception.getMessage());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<Map<String, String>> tratarConflito(IllegalStateException exception) {
        return respostaErro(HttpStatus.CONFLICT, exception.getMessage());
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<Map<String, String>> tratarAcessoNegado(AccessDeniedException exception) {
        return respostaErro(HttpStatus.FORBIDDEN, exception.getMessage());
    }

    private ResponseEntity<Map<String, String>> respostaErro(HttpStatus status, String mensagem) {
        return ResponseEntity.status(status).body(Map.of("erro", mensagem));
    }
}
