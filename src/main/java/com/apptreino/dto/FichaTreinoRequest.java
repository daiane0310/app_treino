package com.apptreino.dto;

import java.time.DayOfWeek;
import java.util.List;

public record FichaTreinoRequest(
        String nome, String descricao, Boolean ativo, List<DayOfWeek> diasSemana,
        List<Item> exercicios, String versao
) {
    public record Item(Long id, Long exercicioId, String observacoes, List<SeriePrescritaRequest> seriesPrescritas) {}
}
