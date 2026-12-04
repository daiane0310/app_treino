package com.apptreino.controller;

import com.apptreino.dto.PersonalResumoResponse;
import com.apptreino.model.StatusExecucaoTreino;
import com.apptreino.model.TipoUsuario;
import com.apptreino.model.Usuario;
import com.apptreino.repository.ExecucaoTreinoRepository;
import com.apptreino.repository.TreinoRepository;
import com.apptreino.repository.UsuarioRepository;
import com.apptreino.repository.VinculoPersonalAlunoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class PersonalResumoControllerTest {

    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final VinculoPersonalAlunoRepository vinculos = mock(VinculoPersonalAlunoRepository.class);
    private final TreinoRepository treinos = mock(TreinoRepository.class);
    private final ExecucaoTreinoRepository execucoes = mock(ExecucaoTreinoRepository.class);
    private final Authentication auth = mock(Authentication.class);
    private final PersonalResumoController controller = new PersonalResumoController(usuarios, vinculos, treinos, execucoes);

    @Test
    void limitaAtividadesEUsaTotaisConsultados() {
        autenticar(TipoUsuario.PERSONAL);
        when(vinculos.countByPersonalId(8L)).thenReturn(3L);
        when(treinos.contarAlunosComTreinoAtivo(8)).thenReturn(2L);
        when(treinos.contarPrescricoesAtuais(8)).thenReturn(5L);
        var atividade = new PersonalResumoResponse.Atividade(1, 2, "Aluno", "Treino",
                Instant.EPOCH, StatusExecucaoTreino.CONCLUIDO);
        when(execucoes.atividadesRecentes(8, PageRequest.of(0, 5))).thenReturn(List.of(atividade));
        assertEquals(new PersonalResumoResponse(3, 2, 5, List.of(atividade)), controller.resumo(auth));
    }

    @Test
    void bloqueiaOutroPerfilAntesDeConsultarDados() {
        autenticar(TipoUsuario.ALUNO);
        assertThrows(AccessDeniedException.class, () -> controller.resumo(auth));
        verifyNoInteractions(vinculos, treinos, execucoes);
    }

    private void autenticar(TipoUsuario tipo) {
        String email = "conta@example.test";
        when(auth.getName()).thenReturn(email);
        when(usuarios.findByEmail(email)).thenReturn(Optional.of(
                new Usuario(8L, "Conta fictícia", email, null, tipo)));
    }
}
