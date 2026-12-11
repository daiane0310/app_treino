package com.apptreino.controller;

import com.apptreino.dto.FichaTreinoRequest;
import com.apptreino.dto.FichaTreinoResponse;
import com.apptreino.dto.TreinoCreateRequest;
import com.apptreino.dto.TreinoResponse;
import com.apptreino.dto.TreinoUpdateRequest;
import com.apptreino.service.FichaTreinoService;
import com.apptreino.service.TreinoService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@RestController
public class TreinoController {

    private final TreinoService treinoService;

    private final FichaTreinoService fichas;

    public TreinoController(TreinoService treinoService, FichaTreinoService fichas) {
        this.treinoService = treinoService;
        this.fichas = fichas;
    }

    @PostMapping("/alunos/{alunoId}/fichas")
    public ResponseEntity<Map<String, Long>> criarFicha(
            @PathVariable Long alunoId, @RequestBody FichaTreinoRequest ficha, Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", fichas.criar(alunoId, ficha, auth)));
    }

    @GetMapping("/treinos/{treinoId}/ficha")
    public FichaTreinoResponse consultarFicha(@PathVariable Long treinoId, Authentication auth) {
        return fichas.consultar(treinoId, auth);
    }

    @PutMapping("/treinos/{treinoId}/ficha")
    public Map<String, Long> atualizarFicha(
            @PathVariable Long treinoId, @RequestBody FichaTreinoRequest ficha, Authentication auth) {
        return Map.of("id", fichas.atualizar(treinoId, ficha, auth));
    }

    @PostMapping("/alunos/{alunoId}/treinos")
    public ResponseEntity<TreinoResponse> criarTreino(
            @PathVariable Long alunoId,
            @RequestBody TreinoCreateRequest request,
            Authentication authentication
    ) {
        TreinoResponse treino = treinoService.criarTreino(alunoId, request, authentication);
        return ResponseEntity.status(HttpStatus.CREATED).body(treino);
    }

    @GetMapping("/alunos/{alunoId}/treinos")
    public ResponseEntity<List<TreinoResponse>> listarTreinosDoAluno(
            @PathVariable Long alunoId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(treinoService.listarTreinosDoAluno(alunoId, authentication));
    }

    @GetMapping("/alunos/me/treinos")
    public ResponseEntity<List<TreinoResponse>> listarMeusTreinos(
            Authentication authentication
    ) {
        return ResponseEntity.ok(treinoService.listarTreinosDoAlunoAutenticado(authentication));
    }

    @PutMapping("/treinos/{treinoId}")
    public ResponseEntity<TreinoResponse> atualizarTreino(
            @PathVariable Long treinoId,
            @RequestBody TreinoUpdateRequest request,
            Authentication authentication
    ) {
        return ResponseEntity.ok(
                treinoService.atualizarTreino(treinoId, request, authentication)
        );
    }

    @GetMapping("/treinos/{treinoId}")
    public ResponseEntity<TreinoResponse> buscarTreinoPorId(
            @PathVariable Long treinoId,
            Authentication authentication
    ) {
        return ResponseEntity.ok(treinoService.buscarTreinoPorId(treinoId, authentication));
    }

    @DeleteMapping("/treinos/{treinoId}")
    public ResponseEntity<Void> excluirTreino(@PathVariable Long treinoId, Authentication authentication) {
        treinoService.excluirTreino(treinoId, authentication);
        return ResponseEntity.noContent().build();
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> tratarCorpoInvalido() {
        return respostaErro(HttpStatus.BAD_REQUEST, "Confira os dados e os dias da semana informados");
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<Map<String, String>> tratarNaoEncontrado(NoSuchElementException exception) {
        return respostaErro(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<Map<String, String>> tratarRequisicaoInvalida(IllegalArgumentException exception) {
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
