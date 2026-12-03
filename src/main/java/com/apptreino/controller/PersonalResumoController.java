package com.apptreino.controller;

import com.apptreino.dto.PersonalResumoResponse;
import com.apptreino.model.TipoUsuario;
import com.apptreino.repository.ExecucaoTreinoRepository;
import com.apptreino.repository.TreinoRepository;
import com.apptreino.repository.UsuarioRepository;
import com.apptreino.repository.VinculoPersonalAlunoRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PersonalResumoController {

    private final UsuarioRepository usuarios;
    private final VinculoPersonalAlunoRepository vinculos;
    private final TreinoRepository treinos;
    private final ExecucaoTreinoRepository execucoes;

    public PersonalResumoController(UsuarioRepository usuarios, VinculoPersonalAlunoRepository vinculos,
                                    TreinoRepository treinos, ExecucaoTreinoRepository execucoes) {
        this.usuarios = usuarios;
        this.vinculos = vinculos;
        this.treinos = treinos;
        this.execucoes = execucoes;
    }

    @GetMapping("/personais/me/resumo")
    @Transactional(readOnly = true)
    public PersonalResumoResponse resumo(Authentication auth) {
        long id = usuarios.findByEmail(auth.getName())
                .filter(u -> u.getTipo() == TipoUsuario.PERSONAL)
                .orElseThrow(() -> new AccessDeniedException("Acesso permitido somente para Personal"))
                .getId();
        return new PersonalResumoResponse(vinculos.countByPersonalId(id), treinos.contarAlunosComTreinoAtivo(id),
                treinos.contarPrescricoesAtuais(id), execucoes.atividadesRecentes(id, PageRequest.of(0, 5)));
    }
}
