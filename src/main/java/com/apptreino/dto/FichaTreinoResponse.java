package com.apptreino.dto;

import java.util.List;

public record FichaTreinoResponse(TreinoResponse treino, List<TreinoExercicioResponse> exercicios, String versao) {}
