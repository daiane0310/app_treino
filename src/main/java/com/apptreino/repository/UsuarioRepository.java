package com.apptreino.repository;

import com.apptreino.model.TipoUsuario;
import com.apptreino.model.Usuario;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.Optional;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    Optional<Usuario> findByEmail(String email);

    @Query("""
            select u from Usuario u
            where lower(trim(u.email)) = :email
            """)
    java.util.List<Usuario> buscarPorEmailNormalizado(String email, Pageable limite);

    long countByTipo(TipoUsuario tipo);

    @Query("""
            select u from Usuario u
            where (:tipo is null or u.tipo = :tipo)
              and (locate(lower(:busca), lower(u.nome)) > 0
                   or locate(lower(:busca), lower(u.email)) > 0 or :busca = '')
              and (:semVinculo = false or (u.tipo = com.apptreino.model.TipoUsuario.ALUNO
                   and not exists (select v.id from VinculoPersonalAluno v where v.aluno = u)))
            """)
    Page<Usuario> pesquisar(String busca, TipoUsuario tipo, boolean semVinculo, Pageable pagina);
}
