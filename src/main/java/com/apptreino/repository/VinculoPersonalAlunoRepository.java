package com.apptreino.repository;

import com.apptreino.model.VinculoPersonalAluno;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface VinculoPersonalAlunoRepository extends JpaRepository<VinculoPersonalAluno, Long> {

    long countByPersonalId(Long personalId);

    boolean existsByAlunoId(Long alunoId);

    Optional<VinculoPersonalAluno> findByAlunoId(Long alunoId);

    List<VinculoPersonalAluno> findAllByPersonalId(Long personalId);

    boolean existsByPersonalIdAndAlunoId(Long personalId, Long alunoId);

    @EntityGraph(attributePaths = {"personal", "aluno"})
    @Query("""
            select v from VinculoPersonalAluno v join v.aluno a join v.personal p
            where :busca = '' or locate(lower(:busca), lower(a.nome)) > 0
                  or locate(lower(:busca), lower(a.email)) > 0 or locate(lower(:busca), lower(p.nome)) > 0
                  or locate(lower(:busca), lower(p.email)) > 0
            """)
    Page<VinculoPersonalAluno> pesquisar(String busca, Pageable pagina);
}
