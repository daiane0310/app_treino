package com.apptreino.dto;

import org.springframework.data.domain.Page;
import java.util.List;

public record PaginaAdminResponse<T>(List<T> itens, int pagina, int totalPaginas, long totalItens) {

    public PaginaAdminResponse(Page<T> resultado) {
        this(resultado.getContent(), resultado.getNumber(), resultado.getTotalPages(), resultado.getTotalElements());
    }
}
