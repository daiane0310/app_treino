package com.apptreino.dto;

import org.springframework.data.domain.Slice;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record AcompanhamentoResponse(long concluidos, Pagina<Ponto> resultados) {

    public record Opcao(long id, String nome) {}

    public record Ponto(long execucaoId, Instant iniciadoEm, BigDecimal carga, Integer repeticoes) {}

    public record Pagina<T>(List<T> itens, int pagina, boolean temProxima) {
        public Pagina(Slice<T> resultado) {
            this(resultado.getContent(), resultado.getNumber(), resultado.hasNext());
        }
    }
}
