package com.apptreino.repository;

import com.apptreino.model.ExecucaoTreino;
import com.apptreino.model.StatusExecucaoTreino;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import com.apptreino.dto.AcompanhamentoResponse.Opcao;
import com.apptreino.dto.AcompanhamentoResponse.Ponto;
import com.apptreino.dto.PersonalResumoResponse.Atividade;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

public interface ExecucaoTreinoRepository extends JpaRepository<ExecucaoTreino, Long> {

    @Lock(LockModeType.PESSIMISTIC_READ)
    @Query("select e from ExecucaoTreino e where e.id = :id")
    Optional<ExecucaoTreino> findByIdForResultSave(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select e from ExecucaoTreino e where e.id = :id")
    Optional<ExecucaoTreino> findByIdForFinalizacao(@Param("id") Long id);

    boolean existsByTreinoIdAndAlunoIdAndStatus(
            Long treinoId,
            Long alunoId,
            StatusExecucaoTreino status
    );

    List<ExecucaoTreino> findAllByAlunoIdOrderByIniciadoEmDesc(Long alunoId);

    String ESCOPO_PERSONAL = """
            e.treino.personal.id = :personal and exists (
                select v.id from VinculoPersonalAluno v
                where v.aluno.id = e.aluno.id and v.personal.id = :personal
                  and (v.tipoEncerramento is null or v.tipoEncerramento <> 'CORRECAO')
                  and (
                    (e.treino.periodo.id = v.id
                      and (v.iniciadoEm is null or e.iniciadoEm >= v.iniciadoEm)
                      and (v.encerradoEm is null or (
                         e.status = com.apptreino.model.StatusExecucaoTreino.CONCLUIDO
                         and e.finalizadoEm < v.encerradoEm and e.iniciadoEm < v.encerradoEm)))
                    or (e.treino.periodo is null and v.iniciadoEm is null and v.encerradoEm is null
                        and e.treino.criadoEm >= v.criadoEm)
                  ))
            """;
    String ESCOPO = " e.aluno.id = :aluno and (:personal is null or (" + ESCOPO_PERSONAL + ")) ";

    @Query("select count(e) > 0 from ExecucaoTreino e where e.id = :id and " + ESCOPO_PERSONAL)
    boolean podeConsultarComoPersonal(long id, long personal);

    String PERIODO = " and (cast(:inicio as Instant) is null or e.iniciadoEm >= :inicio)"
            + " and (cast(:fim as Instant) is null or e.iniciadoEm < :fim)";
    String CONCLUIDO = " and e.status = com.apptreino.model.StatusExecucaoTreino.CONCLUIDO";

    @Query("select e from ExecucaoTreino e where " + ESCOPO
            + " and (:treino is null or e.treino.id = :treino)"
            + " and (:status is null or e.status = :status)" + PERIODO)
    Page<ExecucaoTreino> historico(long aluno, Long personal, Long treino, StatusExecucaoTreino status,
                                  Instant inicio, Instant fim, Pageable pagina);

    @Query("select new com.apptreino.dto.AcompanhamentoResponse$Opcao(e.treino.id, max(e.treinoNomeSnapshot))"
            + " from ExecucaoTreino e where " + ESCOPO
            + " group by e.treino.id order by max(e.treinoNomeSnapshot), e.treino.id")
    Slice<Opcao> treinos(long aluno, Long personal, Pageable pagina);

    @Query("select count(e) from ExecucaoTreino e where " + ESCOPO + CONCLUIDO + PERIODO)
    long frequencia(long aluno, Long personal, Instant inicio, Instant fim);

    @Query("""
            select new com.apptreino.dto.PersonalResumoResponse$Atividade(
                e.id, e.aluno.id, e.aluno.nome, e.treinoNomeSnapshot, e.iniciadoEm, e.status)
            from ExecucaoTreino e where
            """ + ESCOPO_PERSONAL + " order by e.iniciadoEm desc, e.id desc")
    List<Atividade> atividadesRecentes(long personal, Pageable pagina);

    String EXERCICIOS = " from ExecucaoExercicio x join x.execucaoTreino e ";
    String SERIES = " join ExecucaoSerie s on s.execucaoExercicio = x ";
    String RESULTADO = " and (s.cargaUtilizada is not null or s.repeticoes is not null)";

    @Query("select new com.apptreino.dto.AcompanhamentoResponse$Opcao(x.exercicioIdSnapshot, max(x.exercicioNomeSnapshot))"
            + EXERCICIOS + SERIES + " where " + ESCOPO + CONCLUIDO + RESULTADO
            + " group by x.exercicioIdSnapshot order by max(x.exercicioNomeSnapshot), x.exercicioIdSnapshot")
    Slice<Opcao> exercicios(long aluno, Long personal, Pageable pagina);

    @Query("select new com.apptreino.dto.AcompanhamentoResponse$Ponto(e.id, e.iniciadoEm, max(s.cargaUtilizada), max(s.repeticoes))"
            + EXERCICIOS + SERIES + " where " + ESCOPO + CONCLUIDO + PERIODO + RESULTADO
            + " and x.exercicioIdSnapshot = :exercicio group by e.id, e.iniciadoEm order by e.iniciadoEm desc, e.id desc")
    Slice<Ponto> evolucao(long aluno, Long personal, long exercicio, Instant inicio, Instant fim, Pageable pagina);
}
