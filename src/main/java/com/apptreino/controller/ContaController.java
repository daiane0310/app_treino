package com.apptreino.controller;

import com.apptreino.dto.CadastroUsuarioRequest;
import com.apptreino.service.ContaService;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ContaController {
    public record Senha(String senha, String confirmacao, String token) {
        @Override public String toString() { return "Solicitação de senha"; }
    }

    public record Recuperacao(String email) {
        @Override public String toString() { return "Solicitação de recuperação"; }
    }

    private final ContaService contas;

    public ContaController(ContaService contas) {
        this.contas = contas;
    }

    @PostMapping("/usuarios")
    public ResponseEntity<Map<String, Object>> cadastrar(@RequestBody CadastroUsuarioRequest pedido, Authentication auth) {
        var conta = contas.cadastrar(pedido, auth.getName());
        return resposta(HttpStatus.CREATED, Map.of("id", conta.id(), "nome", conta.nome(),
                "email", conta.email(), "tipo", conta.tipo(), "status", conta.status()));
    }

    @GetMapping("/admin/usuarios/{id}/conta")
    public ResponseEntity<ContaService.Conta> consultar(@PathVariable long id) {
        return resposta(HttpStatus.OK, contas.consultar(id));
    }

    @GetMapping("/admin/usuarios/{id}/auditoria")
    public ResponseEntity<List<ContaService.Auditoria>> auditoria(@PathVariable long id) {
        return resposta(HttpStatus.OK, contas.auditoria(id));
    }

    @PutMapping("/admin/usuarios/{id}/conta")
    public ResponseEntity<ContaService.Conta> editar(@PathVariable long id, @RequestBody ContaService.Dados dados,
                                                     Authentication auth) {
        return resposta(HttpStatus.OK, contas.editar(id, dados, auth.getName()));
    }

    @PostMapping("/admin/usuarios/{id}/ativar")
    public ResponseEntity<ContaService.Conta> ativar(@PathVariable long id, Authentication auth) {
        return resposta(HttpStatus.OK, contas.alterarStatus(id, true, auth.getName()));
    }

    @PostMapping("/admin/usuarios/{id}/desativar")
    public ResponseEntity<ContaService.Conta> desativar(@PathVariable long id, Authentication auth) {
        return resposta(HttpStatus.OK, contas.alterarStatus(id, false, auth.getName()));
    }

    @PostMapping("/admin/usuarios/{id}/senha")
    public ResponseEntity<Map<String, String>> redefinir(@PathVariable long id, @RequestBody Senha senha, Authentication auth) {
        contas.redefinir(id, senha.senha(), senha.confirmacao(), auth.getName());
        return resposta(HttpStatus.OK, Map.of("mensagem", "Senha redefinida."));
    }

    @PostMapping("/admin/usuarios/{id}/convite")
    public ResponseEntity<Map<String, String>> reenviar(@PathVariable long id, Authentication auth) {
        if (!contas.reenviar(id, auth.getName())) {
            return erro(HttpStatus.TOO_MANY_REQUESTS, "Aguarde antes de reenviar outro convite.");
        }
        return resposta(HttpStatus.ACCEPTED, Map.of("mensagem", "Reenvio de convite solicitado."));
    }

    @PostMapping("/auth/recuperacao")
    public ResponseEntity<Map<String, String>> recuperar(@RequestBody Recuperacao pedido) {
        contas.recuperar(pedido.email());
        return resposta(HttpStatus.ACCEPTED, Map.of("mensagem",
                "Se houver uma conta disponível, você receberá as instruções por e-mail."));
    }

    @PostMapping("/auth/primeiro-acesso")
    public ResponseEntity<Map<String, String>> primeiroAcesso(@RequestBody Senha senha) {
        return consumir(senha, true);
    }

    @PostMapping("/auth/redefinir-senha")
    public ResponseEntity<Map<String, String>> redefinirPorLink(@RequestBody Senha senha) {
        return consumir(senha, false);
    }

    private ResponseEntity<Map<String, String>> consumir(Senha senha, boolean convite) {
        if (!contas.consumir(senha.token(), senha.senha(), senha.confirmacao(), convite)) {
            return erro(HttpStatus.BAD_REQUEST, "Link inválido ou expirado. Solicite um novo link.");
        }
        return resposta(HttpStatus.OK, Map.of("mensagem", "Senha definida com sucesso."));
    }

    @ExceptionHandler(ContaService.Validacao.class)
    public ResponseEntity<Map<String, Object>> validacao(ContaService.Validacao exception) {
        return resposta(HttpStatus.BAD_REQUEST, Map.of("erro", exception.getMessage(), "campos", exception.getCampos()));
    }

    @ExceptionHandler(ContaService.Conflito.class)
    public ResponseEntity<Map<String, String>> conflito(ContaService.Conflito exception) {
        return erro(HttpStatus.CONFLICT, exception.getMessage());
    }

    @ExceptionHandler(ContaService.EmailIndisponivel.class)
    public ResponseEntity<Map<String, String>> emailIndisponivel(ContaService.EmailIndisponivel exception) {
        return erro(HttpStatus.SERVICE_UNAVAILABLE, exception.getMessage());
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<Map<String, String>> naoEncontrado(NoSuchElementException exception) {
        return erro(HttpStatus.NOT_FOUND, exception.getMessage());
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<Map<String, String>> corpoInvalido() {
        return erro(HttpStatus.BAD_REQUEST, "Envie os dados em um objeto JSON válido.");
    }

    @ExceptionHandler(DataIntegrityViolationException.class)
    public ResponseEntity<Map<String, String>> falhaIntegridade(HttpServletRequest request) {
        LoggerFactory.getLogger(ContaController.class).error("Falha de integridade ao persistir dados de conta");
        return erro(HttpStatus.INTERNAL_SERVER_ERROR, "/usuarios".equals(request.getRequestURI())
                ? "Não foi possível cadastrar o usuário" : "Não foi possível concluir a operação.");
    }

    private static ResponseEntity<Map<String, String>> erro(HttpStatus status, String mensagem) {
        return resposta(status, Map.of("erro", mensagem));
    }

    private static <T> ResponseEntity<T> resposta(HttpStatus status, T corpo) {
        return ResponseEntity.status(status).cacheControl(CacheControl.noStore()).body(corpo);
    }
}
