package com.apptreino.controller;

import com.apptreino.dto.AcompanhamentoResponse;
import com.apptreino.dto.AcompanhamentoResponse.Opcao;
import com.apptreino.dto.AcompanhamentoResponse.Pagina;
import com.apptreino.dto.ExecucaoTreinoResumoResponse;
import com.apptreino.model.StatusExecucaoTreino;
import com.apptreino.model.TipoUsuario;
import com.apptreino.model.Usuario;
import com.apptreino.repository.ExecucaoTreinoRepository;
import com.apptreino.repository.UsuarioRepository;
import com.apptreino.repository.VinculoPersonalAlunoRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping({"/alunos/me/acompanhamento", "/alunos/{alunoId}/acompanhamento"})
@Transactional(readOnly = true)
public class AcompanhamentoController {

    private final ExecucaoTreinoRepository execucoes;
    private final UsuarioRepository usuarios;
    private final VinculoPersonalAlunoRepository vinculos;

    public AcompanhamentoController(ExecucaoTreinoRepository execucoes, UsuarioRepository usuarios,
                                     VinculoPersonalAlunoRepository vinculos) {
        this.execucoes = execucoes;
        this.usuarios = usuarios;
        this.vinculos = vinculos;
    }

    @GetMapping("/historico")
    public Pagina<ExecucaoTreinoResumoResponse> historico(
            @PathVariable(required = false) Long alunoId, @RequestParam(required = false) Long treino,
            @RequestParam(required = false) StatusExecucaoTreino status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fim,
            @RequestParam(defaultValue = "0") int pagina, Authentication auth) {
        var escopo = escopo(alunoId, auth);
        var ordem = Sort.by(Sort.Direction.DESC, "iniciadoEm", "id");
        return new Pagina<>(execucoes.historico(escopo.aluno(), escopo.personal(), treino, status, inicio, fim,
                pagina(pagina, inicio, fim).withSort(ordem)).map(ExecucaoTreinoResumoResponse::new));
    }

    @GetMapping("/treinos")
    public Pagina<Opcao> treinos(@PathVariable(required = false) Long alunoId,
                                 @RequestParam(defaultValue = "0") int pagina, Authentication auth) {
        var escopo = escopo(alunoId, auth);
        return new Pagina<>(execucoes.treinos(escopo.aluno(), escopo.personal(), pagina(pagina, null, null)));
    }

    @GetMapping("/exercicios")
    public Pagina<Opcao> exercicios(@PathVariable(required = false) Long alunoId,
                                       @RequestParam(defaultValue = "0") int pagina, Authentication auth) {
        var escopo = escopo(alunoId, auth);
        return new Pagina<>(execucoes.exercicios(escopo.aluno(), escopo.personal(), pagina(pagina, null, null)));
    }

    @GetMapping("/evolucao")
    public AcompanhamentoResponse evolucao(
            @PathVariable(required = false) Long alunoId, @RequestParam(required = false) Long exercicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant inicio,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE_TIME) Instant fim,
            @RequestParam(defaultValue = "0") int pagina, Authentication auth) {
        var escopo = escopo(alunoId, auth);
        var pedido = pagina(pagina, inicio, fim);
        long total = execucoes.frequencia(escopo.aluno(), escopo.personal(), inicio, fim);
        var resultados = exercicio == null ? new Pagina<AcompanhamentoResponse.Ponto>(List.of(), 0, false)
                : new Pagina<>(execucoes.evolucao(escopo.aluno(), escopo.personal(), exercicio, inicio, fim, pedido));
        return new AcompanhamentoResponse(total, resultados);
    }

    @ExceptionHandler({IllegalArgumentException.class, MethodArgumentTypeMismatchException.class})
    public ResponseEntity<Map<String, String>> filtroInvalido() {
        return ResponseEntity.badRequest().body(Map.of("erro", "Confira o período e os filtros informados"));
    }

    private PageRequest pagina(int numero, Instant inicio, Instant fim) {
        if (numero < 0 || (long) numero * 20 > Integer.MAX_VALUE
                || (inicio != null && fim != null && !inicio.isBefore(fim))) {
            throw new IllegalArgumentException("Filtro inválido");
        }
        return PageRequest.of(numero, 20);
    }

    private record Escopo(long aluno, Long personal) {}

    private Escopo escopo(Long alunoId, Authentication auth) {
        Usuario usuario = usuarios.findByEmail(auth.getName())
                .orElseThrow(() -> new AccessDeniedException("Conta indisponível"));
        if (alunoId == null && usuario.getTipo() == TipoUsuario.ALUNO) {
            return new Escopo(usuario.getId(), null);
        }
        if (alunoId != null && usuario.getTipo() == TipoUsuario.ADMIN) {
            return new Escopo(alunoId, null);
        }
        if (alunoId != null && usuario.getTipo() == TipoUsuario.PERSONAL
                && vinculos.existsByPersonalIdAndAlunoId(usuario.getId(), alunoId)) {
            return new Escopo(alunoId, usuario.getId());
        }
        throw new AccessDeniedException("Acompanhamento indisponível para esta conta");
    }
}
