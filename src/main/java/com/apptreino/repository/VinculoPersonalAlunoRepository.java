package com.apptreino.repository;

import com.apptreino.model.VinculoPersonalAluno;
import com.apptreino.model.Usuario;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface VinculoPersonalAlunoRepository extends JpaRepository<VinculoPersonalAluno, Long> {

    @Query("select count(v) from VinculoPersonalAluno v where v.personal.id = :personalId and v.encerradoEm is null")
    long countByPersonalId(Long personalId);

    @Query("select count(v) > 0 from VinculoPersonalAluno v where v.aluno.id = :alunoId and v.encerradoEm is null")
    boolean existsByAlunoId(Long alunoId);

    @Query("select v from VinculoPersonalAluno v where v.aluno.id = :alunoId and v.encerradoEm is null")
    Optional<VinculoPersonalAluno> findByAlunoId(Long alunoId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select v from VinculoPersonalAluno v where v.aluno.id = :alunoId and v.encerradoEm is null")
    Optional<VinculoPersonalAluno> bloquearParaEncerrar(Long alunoId);

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select v from VinculoPersonalAluno v where v.aluno.id = :alunoId and v.encerradoEm is null")
    Optional<VinculoPersonalAluno> bloquearVinculoAtual(Long alunoId);

    @Query("select v from VinculoPersonalAluno v where v.personal.id = :personalId and v.encerradoEm is null")
    List<VinculoPersonalAluno> findAllByPersonalId(Long personalId);

    @Query("""
            select count(v) > 0 from VinculoPersonalAluno v
            where v.personal.id = :personalId and v.aluno.id = :alunoId and v.encerradoEm is null
            """)
    boolean existsByPersonalIdAndAlunoId(Long personalId, Long alunoId);

    @Query("""
            select count(v) > 0 from VinculoPersonalAluno v
            where v.personal.id = :personalId and v.aluno.id = :alunoId
              and (v.tipoEncerramento is null or v.tipoEncerramento <> 'CORRECAO')
            """)
    boolean temVinculoHistorico(Long personalId, Long alunoId);

    @Query("""
            select u from Usuario u where exists (
                select v.id from VinculoPersonalAluno v
                where v.aluno = u and v.personal.id = :personalId
                  and v.encerradoEm is not null and v.tipoEncerramento <> 'CORRECAO')
              and not exists (select a.id from VinculoPersonalAluno a
                              where a.personal.id = :personalId and a.aluno = u and a.encerradoEm is null)
            order by u.nome, u.id
            """)
    List<Usuario> listarAntigosAlunos(Long personalId);

    long countByEncerradoEmIsNull();

    @EntityGraph(attributePaths = {"personal", "aluno"})
    @Query("""
            select v from VinculoPersonalAluno v join v.aluno a join v.personal p
            where :busca = '' or locate(lower(:busca), lower(a.nome)) > 0
                  or locate(lower(:busca), lower(a.email)) > 0 or locate(lower(:busca), lower(p.nome)) > 0
                  or locate(lower(:busca), lower(p.email)) > 0
            """)
    Page<VinculoPersonalAluno> pesquisar(String busca, Pageable pagina);
}
