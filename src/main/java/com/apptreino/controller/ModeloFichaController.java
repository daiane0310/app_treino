package com.apptreino.controller;

import com.apptreino.dto.ModeloFichaRequest;
import com.apptreino.dto.ModeloFichaResponse;
import com.apptreino.service.ModeloFichaService;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/modelos-ficha")
public class ModeloFichaController {
    private final ModeloFichaService modelos;

    public ModeloFichaController(ModeloFichaService modelos) { this.modelos = modelos; }

    @GetMapping
    List<ModeloFichaResponse> listar(Authentication auth) { return modelos.listar(auth); }

    @PostMapping
    ResponseEntity<ModeloFichaResponse> criar(@RequestBody ModeloFichaRequest request, Authentication auth) {
        return ResponseEntity.status(HttpStatus.CREATED).body(modelos.criar(request, auth));
    }

    @PutMapping("/{id}")
    ModeloFichaResponse atualizar(@PathVariable Long id, @RequestBody ModeloFichaRequest request, Authentication auth) {
        return modelos.atualizar(id, request, auth);
    }

    @ExceptionHandler(IllegalArgumentException.class)
    ResponseEntity<Map<String, String>> invalidos(IllegalArgumentException e) {
        return ResponseEntity.badRequest().body(Map.of("erro", e.getMessage()));
    }

    @ExceptionHandler(NoSuchElementException.class)
    ResponseEntity<Map<String, String>> indisponivel(NoSuchElementException e) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("erro", e.getMessage()));
    }

    @ExceptionHandler({IllegalStateException.class, OptimisticLockingFailureException.class})
    ResponseEntity<Map<String, String>> conflito() {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(
                Map.of("erro", "O modelo foi atualizado. Recarregue os dados para tentar novamente."));
    }
}
