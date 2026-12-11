package com.apptreino.controller;

import com.apptreino.dto.LoginRequest;
import com.apptreino.dto.LoginResponse;
import com.apptreino.model.Usuario;
import com.apptreino.model.StatusConta;
import com.apptreino.service.ContaService;
import org.springframework.data.domain.PageRequest;
import com.apptreino.repository.UsuarioRepository;
import com.apptreino.security.JwtService;
import org.springframework.http.HttpStatus;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.http.ResponseEntity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private final UsuarioRepository usuarioRepository;
    private final BCryptPasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final String hashDeComparacao;

    public AuthController(
            UsuarioRepository usuarioRepository,
            BCryptPasswordEncoder passwordEncoder,
            JwtService jwtService
    ) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.hashDeComparacao = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest loginRequest) {
        if (loginRequest.getEmail() == null || loginRequest.getEmail().isBlank()
                || loginRequest.getSenha() == null) {
            return credenciaisInvalidas();
        }
        Optional<Usuario> usuarioEncontrado = usuarioRepository.findByEmail(loginRequest.getEmail());
        if (usuarioEncontrado.isEmpty()) {
            var correspondencias = usuarioRepository.buscarPorEmailNormalizado(
                    ContaService.normalizarEmail(loginRequest.getEmail()), PageRequest.of(0, 2));
            if (correspondencias.size() == 1) {
                usuarioEncontrado = Optional.of(correspondencias.getFirst());
            }
        }
        String hash = usuarioEncontrado.map(Usuario::getSenha).orElse(hashDeComparacao);
        boolean senhaValida = passwordEncoder.matches(loginRequest.getSenha(), hash);
        if (usuarioEncontrado.isEmpty() || !senhaValida
                || usuarioEncontrado.get().getStatus() != StatusConta.ATIVA) {
            return credenciaisInvalidas();
        }

        Usuario usuario = usuarioEncontrado.get();
        String token = jwtService.gerarToken(usuario);

        return ResponseEntity.ok(new LoginResponse(
                usuario.getId(),
                usuario.getNome(),
                usuario.getEmail(),
                usuario.getTipo(),
                token
        ));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> tratarCorpoInvalido() {
        return ResponseEntity.badRequest().body(Map.of("erro", "Dados de login inválidos"));
    }

    private ResponseEntity<Map<String, String>> credenciaisInvalidas() {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED)
                .body(Map.of("erro", "E-mail ou senha inválidos"));
    }
}
