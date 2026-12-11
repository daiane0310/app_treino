package com.apptreino.service;

import com.apptreino.dto.ModeloFichaRequest;
import com.apptreino.dto.ModeloFichaResponse;
import com.apptreino.model.ModeloFicha;
import com.apptreino.model.TipoUsuario;
import com.apptreino.repository.ExercicioRepository;
import com.apptreino.repository.ModeloFichaRepository;
import com.apptreino.repository.UsuarioRepository;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Objects;

@Service
public class ModeloFichaService {
    private final ModeloFichaRepository modelos;
    private final ExercicioRepository exercicios;
    private final UsuarioRepository usuarios;

    public ModeloFichaService(ModeloFichaRepository modelos, ExercicioRepository exercicios, UsuarioRepository usuarios) {
        this.modelos = modelos;
        this.exercicios = exercicios;
        this.usuarios = usuarios;
    }

    @Transactional(readOnly = true)
    public List<ModeloFichaResponse> listar(Authentication auth) {
        Long personalId = escopo(auth);
        return modelos.listar(personalId).stream()
                .map(modelo -> new ModeloFichaResponse(modelo, Objects.equals(modelo.getPersonalId(), personalId)))
                .toList();
    }

    @Transactional
    public ModeloFichaResponse criar(ModeloFichaRequest request, Authentication auth) {
        Long personalId = escopo(auth);
        return salvar(new ModeloFicha(personalId), request, personalId);
    }

    @Transactional
    public ModeloFichaResponse atualizar(Long id, ModeloFichaRequest request, Authentication auth) {
        Long personalId = escopo(auth);
        ModeloFicha modelo = modelos.findById(id)
                .filter(item -> Objects.equals(item.getPersonalId(), personalId))
                .orElseThrow(() -> new NoSuchElementException("Modelo editável não encontrado"));
        if (request.versao() == null) {
            throw new IllegalArgumentException("Informe a versão do modelo");
        }
        if (!request.versao().equals(modelo.getVersao())) {
            throw new IllegalStateException("O modelo foi atualizado. Recarregue os dados para tentar novamente.");
        }
        return salvar(modelo, request, personalId);
    }

    private ModeloFichaResponse salvar(ModeloFicha modelo, ModeloFichaRequest request, Long personalId) {
        String nome = texto(request.nome(), 255, "Nome do modelo");
        if (nome == null) {
            throw new IllegalArgumentException("Informe o nome do modelo");
        }
        var dias = request.diasSemana();
        if (dias == null || dias.stream().anyMatch(Objects::isNull) || new HashSet<>(dias).size() != dias.size()) {
            throw new IllegalArgumentException("Informe dias da semana válidos e sem repetições");
        }
        if (request.exercicios() == null || request.exercicios().isEmpty() || request.exercicios().size() > 100) {
            throw new IllegalArgumentException("Informe entre 1 e 100 exercícios");
        }

        var ids = new HashSet<Long>();
        var itens = new ArrayList<ModeloFichaRequest.Item>();
        for (var item : request.exercicios()) {
            if (item == null || item.exercicioId() == null || !ids.add(item.exercicioId())) {
                throw new IllegalArgumentException("Selecione exercícios distintos");
            }
            exercicios.findById(item.exercicioId())
                    .filter(exercicio -> exercicio.isAtivo()
                            && (exercicio.getPersonalId() == null || exercicio.getPersonalId().equals(personalId)))
                    .orElseThrow(() -> new IllegalArgumentException("Exercício indisponível neste catálogo"));
            SeriesPrescritasValidator.validar(item.seriesPrescritas());
            itens.add(new ModeloFichaRequest.Item(item.exercicioId(), texto(item.observacoes(), 4000, "Orientações"),
                    List.copyOf(item.seriesPrescritas())));
        }
        modelo.atualizar(nome, texto(request.descricao(), 4000, "Descrição"), dias.stream().sorted().toList(), itens);
        return new ModeloFichaResponse(modelos.saveAndFlush(modelo), true);
    }

    private String texto(String valor, int limite, String campo) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        String texto = valor.trim();
        if (texto.length() > limite || texto.indexOf(0) >= 0) {
            throw new IllegalArgumentException(campo + " inválido. Limite de " + limite + " caracteres.");
        }
        return texto;
    }

    private Long escopo(Authentication auth) {
        var usuario = usuarios.findByEmail(auth.getName())
                .orElseThrow(() -> new AccessDeniedException("Usuário não encontrado"));
        return switch (usuario.getTipo()) {
            case ADMIN -> null;
            case PERSONAL -> usuario.getId();
            default -> throw new AccessDeniedException("Acesso restrito ao catálogo de modelos");
        };
    }
}
