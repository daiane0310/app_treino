package com.apptreino.repository;

import com.apptreino.model.Treino;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface TreinoRepository extends JpaRepository<Treino, Long> {

    List<Treino> findAllByAlunoId(Long alunoId);
    List<Treino> findAllByAlunoIdAndAtivoTrue(Long alunoId);

    List<Treino> findAllByPersonalIdAndAlunoId(Long personalId, Long alunoId);

    String PRESCRICAO_ATUAL = """
            t.personal.id = :personal and exists (
                select v.id from VinculoPersonalAluno v
                where v.aluno = t.aluno and v.personal.id = :personal and t.criadoEm >= v.criadoEm)
            """;

    @Query("select count(t) from Treino t where " + PRESCRICAO_ATUAL)
    long contarPrescricoesAtuais(long personal);

    @Query("select count(distinct t.aluno.id) from Treino t where " + PRESCRICAO_ATUAL + " and t.ativo = true")
    long contarAlunosComTreinoAtivo(long personal);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT treino FROM Treino treino WHERE treino.id = :id")
    Optional<Treino> findByIdForUpdate(@Param("id") Long id);
}
