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

    String PERIODO_COMPATIVEL = """
            ((t.periodo.id = v.id) or
                (t.periodo is null and v.iniciadoEm is null and v.encerradoEm is null))
            """;

    String PRESCRICAO_VISIVEL = """
            t.personal.id = :personal and exists (
                select v.id from VinculoPersonalAluno v
                where v.aluno.id = t.aluno.id and v.personal.id = :personal
                  and (v.tipoEncerramento is null or v.tipoEncerramento <> 'CORRECAO') and
            """ + PERIODO_COMPATIVEL + ")";

    String PRESCRICAO_ATUAL = """
            t.personal.id = :personal and exists (
                select v.id from VinculoPersonalAluno v
                where v.aluno.id = t.aluno.id and v.personal.id = :personal and v.encerradoEm is null and
            """ + PERIODO_COMPATIVEL + " and (t.periodo is not null or t.criadoEm >= v.criadoEm))";

    @Query("select t from Treino t where t.aluno.id = :alunoId and " + PRESCRICAO_VISIVEL)
    List<Treino> findAllByPersonalIdAndAlunoId(Long personal, Long alunoId);

    @Query("select count(t) > 0 from Treino t where t.id = :id and " + PRESCRICAO_VISIVEL)
    boolean podeConsultar(Long id, Long personal);

    @Query("select count(t) from Treino t where " + PRESCRICAO_ATUAL)
    long contarPrescricoesAtuais(long personal);

    @Query("select count(distinct t.aluno.id) from Treino t where " + PRESCRICAO_ATUAL + " and t.ativo = true")
    long contarAlunosComTreinoAtivo(long personal);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT treino FROM Treino treino WHERE treino.id = :id")
    Optional<Treino> findByIdForUpdate(@Param("id") Long id);
}
