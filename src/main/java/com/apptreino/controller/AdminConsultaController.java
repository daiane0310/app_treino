package com.apptreino.controller;

import com.apptreino.dto.ExercicioResponse;
import com.apptreino.dto.PaginaAdminResponse;
import com.apptreino.dto.AdminUsuarioResumo;
import com.apptreino.dto.VinculoPersonalAlunoResponse;
import com.apptreino.model.TipoUsuario;
import com.apptreino.service.AdminConsultaService;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import java.util.Map;
import java.util.NoSuchElementException;

@RestController
@RequestMapping("/admin")
public class AdminConsultaController {

    private final AdminConsultaService consulta;

    public AdminConsultaController(AdminConsultaService consulta) {
        this.consulta = consulta;
    }

    @GetMapping("/resumo")
    public AdminConsultaService.Resumo resumo() {
        return consulta.resumo();
    }

    @GetMapping("/usuarios")
    public PaginaAdminResponse<AdminUsuarioResumo> usuarios(
            @RequestParam(defaultValue = "") String busca, @RequestParam(required = false) TipoUsuario tipo,
            @RequestParam(defaultValue = "false") boolean semVinculo,
            @RequestParam(defaultValue = "0") int pagina, @RequestParam(defaultValue = "20") int tamanho) {
        return consulta.usuarios(busca.strip(), tipo, semVinculo, pagina(pagina, tamanho, Sort.by("nome", "id")));
    }

    @GetMapping("/usuarios/{id}")
    public AdminUsuarioResumo usuario(@PathVariable long id) {
        return consulta.usuario(id);
    }

    @GetMapping("/vinculos")
    public PaginaAdminResponse<VinculoPersonalAlunoResponse> vinculos(
            @RequestParam(defaultValue = "") String busca, @RequestParam(defaultValue = "0") int pagina,
            @RequestParam(defaultValue = "20") int tamanho) {
        return consulta.vinculos(busca.strip(),
                pagina(pagina, tamanho, Sort.by(Sort.Direction.DESC, "id")));
    }

    @GetMapping("/exercicios")
    public PaginaAdminResponse<ExercicioResponse> exercicios(
            @RequestParam(defaultValue = "") String busca, @RequestParam(required = false) Boolean ativo,
            @RequestParam(defaultValue = "0") int pagina, @RequestParam(defaultValue = "20") int tamanho) {
        return consulta.exercicios(busca.strip(), ativo, pagina(pagina, tamanho, Sort.by("nome", "id")));
    }

    @ExceptionHandler({IllegalArgumentException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Map<String, String>> requisicaoInvalida() {
        return ResponseEntity.badRequest().body(Map.of("erro", "Confira os filtros e a paginação informados"));
    }

    @ExceptionHandler(NoSuchElementException.class)
    public ResponseEntity<Map<String, String>> naoEncontrado(NoSuchElementException erro) {
        return ResponseEntity.status(404).body(Map.of("erro", erro.getMessage()));
    }

    private PageRequest pagina(int pagina, int tamanho, Sort ordenacao) {
        if (pagina < 0 || tamanho < 1 || tamanho > 100 || (long) pagina * tamanho > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("Paginação inválida");
        }
        return PageRequest.of(pagina, tamanho, ordenacao);
    }
}
