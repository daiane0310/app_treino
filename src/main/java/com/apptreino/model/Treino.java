package com.apptreino.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.time.DayOfWeek;
import java.util.Arrays;
import java.util.List;

@Entity
@Table(name = "treinos")
public class Treino {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nome;

    @Column(columnDefinition = "TEXT")
    private String descricao;

    @ManyToOne(optional = false)
    @JoinColumn(name = "aluno_id", nullable = false)
    private Usuario aluno;

    @ManyToOne(optional = false)
    @JoinColumn(name = "personal_id", nullable = false)
    private Usuario personal;

    @ManyToOne
    @JoinColumn(name = "vinculo_periodo_id", updatable = false)
    private VinculoPersonalAluno periodo;

    @Column(nullable = false)
    private boolean ativo;

    @Column(name = "dias_semana", nullable = false)
    private int diasSemana;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private LocalDateTime criadoEm;

    @Column(name = "atualizado_em", nullable = false)
    private LocalDateTime atualizadoEm;

    public Treino() {
    }

    public Treino(String nome, String descricao, Usuario aluno, Usuario personal, boolean ativo) {
        this.nome = nome;
        this.descricao = descricao;
        this.aluno = aluno;
        this.personal = personal;
        this.ativo = ativo;
    }

    public void atribuirPeriodo(VinculoPersonalAluno periodo) {
        this.periodo = periodo;
    }

    public VinculoPersonalAluno getPeriodo() {
        return periodo;
    }

    public boolean pertenceAoPeriodo(VinculoPersonalAluno atual) {
        return atual.getPersonal().getId().equals(personal.getId())
                && (periodo == null ? atual.getIniciadoEm() == null : periodo.getId().equals(atual.getId()));
    }

    public void atualizar(String nome, String descricao, boolean ativo) {
        this.nome = nome;
        this.descricao = descricao;
        this.ativo = ativo;
    }

    @PrePersist
    public void preencherDatas() {
        LocalDateTime agora = LocalDateTime.now();
        criadoEm = agora;
        atualizadoEm = agora;
    }

    @PreUpdate
    public void atualizarData() {
        atualizadoEm = LocalDateTime.now();
    }

    public Long getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getDescricao() {
        return descricao;
    }

    public Usuario getAluno() {
        return aluno;
    }

    public Usuario getPersonal() {
        return personal;
    }

    public boolean isAtivo() {
        return ativo;
    }

    public LocalDateTime getCriadoEm() {
        return criadoEm;
    }

    public LocalDateTime getAtualizadoEm() {
        return atualizadoEm;
    }
    public List<DayOfWeek> getDiasSemana() {
        return Arrays.stream(DayOfWeek.values())
                .filter(dia -> (diasSemana & (1 << (dia.getValue() - 1))) != 0)
                .toList();
    }

    public void programarSemana(List<DayOfWeek> dias) {
        int mascara = 0;
        for (DayOfWeek dia : dias) {
            if (dia == null) {
                throw new IllegalArgumentException("Informe dias da semana válidos");
            }
            mascara |= 1 << (dia.getValue() - 1);
        }
        this.diasSemana = mascara;
    }
}
