package com.apptreino.controller;

import com.apptreino.dto.CadastroUsuarioRequest;
import com.apptreino.dto.UsuarioMeResponse;
import com.apptreino.model.TipoUsuario;
import com.apptreino.repository.CadastroUsuarioRepository;
import com.apptreino.service.UsuarioService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.regex.Pattern;

@RestController
@RequestMapping("/usuarios")
public class UsuarioController {

    private static final Pattern EMAIL = Pattern.compile("[^@\\s]+@[^@\\s.]+(?:\\.[^@\\s.]+)+");
    private static final Logger LOGGER = LoggerFactory.getLogger(UsuarioController.class);

    private final CadastroUsuarioRepository cadastroRepository;
    private final BCryptPasswordEncoder passwordEncoder;
    private final UsuarioService usuarioService;

    public UsuarioController(
            CadastroUsuarioRepository cadastroRepository,
            BCryptPasswordEncoder passwordEncoder,
            UsuarioService usuarioService
    ) {
        this.cadastroRepository = cadastroRepository;
        this.passwordEncoder = passwordEncoder;
        this.usuarioService = usuarioService;
    }

    @PostMapping
    public ResponseEntity<?> cadastrar(@RequestBody CadastroUsuarioRequest request) {
        Map<String, String> campos = new LinkedHashMap<>();
        if (request.nome() == null || request.nome().isBlank() || request.nome().length() > 255
                || request.nome().indexOf(0) >= 0) {
            campos.put("nome", "Informe um nome de até 255 caracteres.");
        }
        if (request.email() == null || request.email().length() > 255
                || request.email().indexOf(0) >= 0 || !EMAIL.matcher(request.email()).matches()) {
            campos.put("email", "Informe um e-mail válido de até 255 caracteres.");
        }
        if (request.senha() == null || request.senha().isBlank()) {
            campos.put("senha", "Informe uma senha.");
        } else if (request.senha().getBytes(StandardCharsets.UTF_8).length > 72) {
            campos.put("senha", "A senha deve ter até 72 bytes em UTF-8.");
        }

        TipoUsuario tipo = switch (request.tipo() == null ? "" : request.tipo()) {
            case "ADMIN" -> TipoUsuario.ADMIN;
            case "PERSONAL" -> TipoUsuario.PERSONAL;
            case "ALUNO" -> TipoUsuario.ALUNO;
            default -> null;
        };
        if (tipo == null) {
            campos.put("tipo", "Selecione um perfil válido.");
        }
        if (!campos.isEmpty()) {
            return cadastroInvalido(campos);
        }
        var id = cadastroRepository.inserir(request.nome(), request.email(),
                passwordEncoder.encode(request.senha()), tipo);
        if (id.isEmpty()) {
            return emailDuplicado();
        }
        return ResponseEntity.status(HttpStatus.CREATED).body(
                new UsuarioMeResponse(id.get(), request.nome(), request.email(), tipo));
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> tratarFalhaDeIntegridade() {
        LOGGER.error("Falha de integridade ao persistir cadastro de usuário");
        return ResponseEntity.internalServerError()
                .body(Map.of("erro", "Não foi possível cadastrar o usuário"));
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, Object>> tratarCorpoInvalido() {
        return cadastroInvalido(Map.of("corpo", "Envie um objeto JSON com os dados do cadastro."));
    }

    private ResponseEntity<Map<String, Object>> cadastroInvalido(Map<String, String> campos) {
        return ResponseEntity.badRequest().body(Map.of("erro", "Dados de cadastro inválidos", "campos", campos));
    }

    private ResponseEntity<Map<String, String>> emailDuplicado() {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("erro", "E-mail já cadastrado"));
    }

    @GetMapping("/me")
    public ResponseEntity<UsuarioMeResponse> buscarUsuarioAutenticado(Authentication authentication) {
        return ResponseEntity.ok(usuarioService.buscarUsuarioAutenticado(authentication));
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<Map<String, String>> tratarNaoEncontrado(NoSuchElementException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(Map.of("erro", exception.getMessage()));
    }
}
