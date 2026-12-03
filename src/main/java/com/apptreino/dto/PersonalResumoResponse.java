package com.apptreino.dto;

import com.apptreino.model.StatusExecucaoTreino;

import java.time.Instant;
import java.util.List;

public record PersonalResumoResponse(long alunos, long alunosComTreinoAtivo, long treinos,
                                     List<Atividade> atividades) {
    public record Atividade(long id, long alunoId, String alunoNome, String treinoNome,
                            Instant iniciadoEm, StatusExecucaoTreino status) {}
}
