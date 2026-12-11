package com.apptreino.dto;

import java.time.DayOfWeek;
import java.util.List;

public record ModeloFichaRequest(String nome, String descricao, List<DayOfWeek> diasSemana,
                                List<Item> exercicios, Long versao) {
    public record Item(Long exercicioId, String observacoes, List<SeriePrescritaRequest> seriesPrescritas) {}
}
