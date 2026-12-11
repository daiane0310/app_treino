package com.apptreino.dto;

import com.apptreino.model.VinculoPersonalAluno;

import java.time.LocalDateTime;
import java.time.Instant;

public class VinculoPersonalAlunoResponse {

    private final Long id;
    private final Long personalId;
    private final String personalNome;
    private final Long alunoId;
    private final String alunoNome;
    private final LocalDateTime criadoEm;
    private final Instant iniciadoEm;
    private final Instant encerradoEm;
    private final String tipoEncerramento;
    private final String motivoEncerramento;
    private final Long encerradoPor;
    private final Long iniciadoPor;

    public VinculoPersonalAlunoResponse(VinculoPersonalAluno vinculo) {
        this.id = vinculo.getId();
        this.personalId = vinculo.getPersonal().getId();
        this.personalNome = vinculo.getPersonal().getNome();
        this.alunoId = vinculo.getAluno().getId();
        this.alunoNome = vinculo.getAluno().getNome();
        this.criadoEm = vinculo.getCriadoEm();
        this.iniciadoEm = vinculo.getIniciadoEm();
        this.encerradoEm = vinculo.getEncerradoEm();
        this.tipoEncerramento = vinculo.getTipoEncerramento();
        this.motivoEncerramento = vinculo.getMotivoEncerramento();
        this.encerradoPor = vinculo.getEncerradoPor() == null ? null : vinculo.getEncerradoPor().getId();
        this.iniciadoPor = vinculo.getIniciadoPor() == null ? null : vinculo.getIniciadoPor().getId();
    }

    public Instant getIniciadoEm() { return iniciadoEm; }
    public Instant getEncerradoEm() { return encerradoEm; }
    public String getTipoEncerramento() { return tipoEncerramento; }
    public String getMotivoEncerramento() { return motivoEncerramento; }
    public Long getEncerradoPor() { return encerradoPor; }
    public Long getIniciadoPor() { return iniciadoPor; }

    public Long getId() {
        return id;
    }

    public Long getPersonalId() {
        return personalId;
    }

    public String getPersonalNome() {
        return personalNome;
    }

    public Long getAlunoId() {
        return alunoId;
    }

    public String getAlunoNome() {
        return alunoNome;
    }

    public LocalDateTime getCriadoEm() {
        return criadoEm;
    }
}
