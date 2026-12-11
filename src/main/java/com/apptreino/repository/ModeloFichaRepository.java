package com.apptreino.repository;

import com.apptreino.model.ModeloFicha;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ModeloFichaRepository extends JpaRepository<ModeloFicha, Long> {
    @Query("""
            select m from ModeloFicha m
            where m.personalId is null or m.personalId = :personalId
            order by m.nome, m.id
            """)
    List<ModeloFicha> listar(Long personalId);
}
