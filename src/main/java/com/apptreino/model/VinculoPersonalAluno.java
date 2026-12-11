package com.apptreino.model;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

import java.time.LocalDateTime;
import java.time.Instant;

@Entity
@Table(name = "vinculos_personal_aluno")
public class VinculoPersonalAluno {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(optional = false)
    @JoinColumn(name = "personal_id", nullable = false)
    private Usuario personal;

    @ManyToOne(optional = false)
    @JoinColumn(name = "aluno_id", nullable = false)
    private Usuario aluno;

    @Column(name = "criado_em", nullable = false, updatable = false)
    private LocalDateTime criadoEm;

    @Column(name = "iniciado_em", updatable = false)
    private Instant iniciadoEm;
    @Column(name = "encerrado_em")
    private Instant encerradoEm;
    @ManyToOne
    @JoinColumn(name = "iniciado_por", updatable = false)
    private Usuario iniciadoPor;
    @ManyToOne
    @JoinColumn(name = "encerrado_por")
    private Usuario encerradoPor;
    @Column(name = "tipo_encerramento")
    private String tipoEncerramento;
    @Column(name = "motivo_encerramento")
    private String motivoEncerramento;

    public VinculoPersonalAluno() {
    }

    public VinculoPersonalAluno(Usuario personal, Usuario aluno) {
        this.personal = personal;
        this.aluno = aluno;
    }

    public VinculoPersonalAluno(Usuario personal, Usuario aluno, Instant inicio, Usuario operador) {
        this(personal, aluno);
        this.iniciadoEm = inicio;
        this.iniciadoPor = operador;
    }

    public void encerrar(Instant fim, Usuario operador, String tipo, String motivo) {
        if (encerradoEm != null || (iniciadoEm != null && !fim.isAfter(iniciadoEm))) {
            throw new IllegalStateException("Período inválido para encerramento");
        }
        encerradoEm = fim;
        encerradoPor = operador;
        tipoEncerramento = tipo;
        motivoEncerramento = motivo;
    }

    public Instant getIniciadoEm() { return iniciadoEm; }
    public Instant getEncerradoEm() { return encerradoEm; }
    public Usuario getIniciadoPor() { return iniciadoPor; }
    public Usuario getEncerradoPor() { return encerradoPor; }
    public String getTipoEncerramento() { return tipoEncerramento; }
    public String getMotivoEncerramento() { return motivoEncerramento; }

    @PrePersist
    public void preencherCriadoEm() {
        if (criadoEm == null) {
            criadoEm = LocalDateTime.now();
        }
    }

    public Long getId() {
        return id;
    }

    public Usuario getPersonal() {
        return personal;
    }

    public Usuario getAluno() {
        return aluno;
    }

    public LocalDateTime getCriadoEm() {
        return criadoEm;
    }
}
