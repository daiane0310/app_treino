package com.apptreino.dto;

import com.apptreino.model.ModeloFicha;
import java.time.DayOfWeek;
import java.util.List;

public record ModeloFichaResponse(Long id, String nome, String descricao, List<DayOfWeek> diasSemana,
                                  List<ModeloFichaRequest.Item> exercicios, boolean editavel, Long versao) {
    public ModeloFichaResponse(ModeloFicha modelo, boolean editavel) {
        this(modelo.getId(), modelo.getNome(), modelo.getDescricao(), modelo.getDiasSemana(),
                modelo.getExercicios(), editavel, modelo.getVersao());
    }
}
