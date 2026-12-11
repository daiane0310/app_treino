package com.apptreino.dto;

import com.apptreino.model.StatusConta;
import com.apptreino.model.TipoUsuario;

public record AdminUsuarioResumo(Long id, String nome, String email, TipoUsuario tipo, StatusConta status) {}
