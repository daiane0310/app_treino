package com.apptreino.service;

import com.apptreino.dto.ExercicioResponse;
import com.apptreino.dto.PaginaAdminResponse;
import com.apptreino.dto.AdminUsuarioResumo;
import com.apptreino.dto.VinculoPersonalAlunoResponse;
import com.apptreino.model.TipoUsuario;
import com.apptreino.model.Usuario;
import com.apptreino.repository.ExercicioRepository;
import com.apptreino.repository.UsuarioRepository;
import com.apptreino.repository.VinculoPersonalAlunoRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.NoSuchElementException;

@Service
@Transactional(readOnly = true)
public class AdminConsultaService {

    private final UsuarioRepository usuarios;
    private final VinculoPersonalAlunoRepository vinculos;
    private final ExercicioRepository exercicios;

    public AdminConsultaService(UsuarioRepository usuarios, VinculoPersonalAlunoRepository vinculos,
                                ExercicioRepository exercicios) {
        this.usuarios = usuarios;
        this.vinculos = vinculos;
        this.exercicios = exercicios;
    }

    public record Resumo(long alunos, long personais, long vinculos) {}

    public Resumo resumo() {
        return new Resumo(usuarios.countByTipo(TipoUsuario.ALUNO),
                usuarios.countByTipo(TipoUsuario.PERSONAL), vinculos.countByEncerradoEmIsNull());
    }

    public PaginaAdminResponse<AdminUsuarioResumo> usuarios(String busca, TipoUsuario tipo,
                                                           boolean semVinculo, PageRequest pagina) {
        return new PaginaAdminResponse<>(usuarios.pesquisar(busca, tipo, semVinculo, pagina)
                .map(AdminConsultaService::usuario));
    }

    public AdminUsuarioResumo usuario(long id) {
        return usuarios.findById(id).map(AdminConsultaService::usuario)
                .orElseThrow(() -> new NoSuchElementException("Usuário não encontrado"));
    }

    public PaginaAdminResponse<VinculoPersonalAlunoResponse> vinculos(String busca, PageRequest pagina) {
        return new PaginaAdminResponse<>(vinculos.pesquisar(busca, pagina).map(VinculoPersonalAlunoResponse::new));
    }

    public PaginaAdminResponse<ExercicioResponse> exercicios(String busca, Boolean ativo, PageRequest pagina) {
        return new PaginaAdminResponse<>(exercicios.pesquisar(busca, ativo, pagina).map(ExercicioResponse::new));
    }

    private static AdminUsuarioResumo usuario(Usuario u) {
        return new AdminUsuarioResumo(u.getId(), u.getNome(), u.getEmail(), u.getTipo(), u.getStatus());
    }
}
