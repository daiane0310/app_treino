package com.apptreino.service;

import com.apptreino.model.TipoUsuario;
import com.apptreino.model.Usuario;
import com.apptreino.repository.ExercicioRepository;
import com.apptreino.repository.UsuarioRepository;
import com.apptreino.repository.VinculoPersonalAlunoRepository;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class AdminConsultaServiceTest {

    private final UsuarioRepository usuarios = mock(UsuarioRepository.class);
    private final VinculoPersonalAlunoRepository vinculos = mock(VinculoPersonalAlunoRepository.class);
    private final AdminConsultaService consulta = new AdminConsultaService(
            usuarios, vinculos, mock(ExercicioRepository.class));

    @Test
    void resumoUsaOsTotaisDosRepositorios() {
        when(usuarios.countByTipo(TipoUsuario.ALUNO)).thenReturn(12L);
        when(usuarios.countByTipo(TipoUsuario.PERSONAL)).thenReturn(3L);
        when(vinculos.countByEncerradoEmIsNull()).thenReturn(8L);
        assertEquals(new AdminConsultaService.Resumo(12, 3, 8), consulta.resumo());
    }

    @Test
    void listaPreservaMetadadosEProjetaAConta() {
        var pagina = PageRequest.of(1, 1);
        var usuario = new Usuario(7L, "Aluno fictício", "conta@example.test", "hash-ficticio", TipoUsuario.ALUNO);
        when(usuarios.pesquisar("conta", TipoUsuario.ALUNO, true, pagina))
                .thenReturn(new PageImpl<>(List.of(usuario), pagina, 3));
        var resultado = consulta.usuarios("conta", TipoUsuario.ALUNO, true, pagina);
        assertEquals(3, resultado.totalItens());
        assertEquals(1, resultado.pagina());
        assertEquals(7L, resultado.itens().getFirst().getId());
    }
}
