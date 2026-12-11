package com.apptreino.model;

import com.apptreino.dto.ModeloFichaRequest;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;
import java.time.DayOfWeek;
import java.util.List;

@Entity
@Table(name = "modelos_ficha")
public class ModeloFicha {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "personal_id", updatable = false)
    private Long personalId;

    @Column(nullable = false)
    private String nome;

    @Column(columnDefinition = "TEXT")
    private String descricao;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "dias_semana", nullable = false)
    private List<DayOfWeek> diasSemana;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    private List<ModeloFichaRequest.Item> exercicios;

    @Version
    @Column(nullable = false)
    private Long versao;

    protected ModeloFicha() {}

    public ModeloFicha(Long personalId) { this.personalId = personalId; }

    public void atualizar(String nome, String descricao, List<DayOfWeek> diasSemana, List<ModeloFichaRequest.Item> exercicios) {
        this.nome = nome;
        this.descricao = descricao;
        this.diasSemana = List.copyOf(diasSemana);
        this.exercicios = List.copyOf(exercicios);
    }

    public Long getId() { return id; }
    public Long getPersonalId() { return personalId; }
    public String getNome() { return nome; }
    public String getDescricao() { return descricao; }
    public List<DayOfWeek> getDiasSemana() { return diasSemana; }
    public List<ModeloFichaRequest.Item> getExercicios() { return exercicios; }
    public Long getVersao() { return versao; }
}
