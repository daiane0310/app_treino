package com.apptreino.repository;

import com.apptreino.model.Exercicio;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ExercicioRepository extends JpaRepository<Exercicio, Long> {

    List<Exercicio> findAllByAtivoTrueOrderByNomeAscIdAsc();

    boolean existsByNomeIgnoreCase(String nome);

    boolean existsByNomeIgnoreCaseAndIdNot(String nome, Long id);

    @Query("""
            select e from Exercicio e
            where (:ativo is null or e.ativo = :ativo)
              and (:busca = '' or locate(lower(:busca), lower(e.nome)) > 0
                   or locate(lower(:busca), lower(e.descricao)) > 0)
            """)
    Page<Exercicio> pesquisar(String busca, Boolean ativo, Pageable pagina);
}
