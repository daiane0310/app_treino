package com.apptreino.service;

import com.apptreino.dto.FichaTreinoRequest;
import com.apptreino.dto.FichaTreinoResponse;
import com.apptreino.dto.SeriePrescritaRequest;
import com.apptreino.dto.TreinoCreateRequest;
import com.apptreino.dto.TreinoUpdateRequest;
import com.apptreino.dto.TreinoExercicioCreateRequest;
import com.apptreino.dto.TreinoExercicioOrdemItemRequest;
import com.apptreino.dto.TreinoExercicioReordenarRequest;
import com.apptreino.dto.TreinoExercicioResponse;
import com.apptreino.dto.TreinoExercicioUpdateRequest;
import com.apptreino.repository.TreinoRepository;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.Objects;
import java.util.Set;
import java.math.BigDecimal;
import java.util.stream.IntStream;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class FichaTreinoService {
    private final TreinoService treinos;
    private final TreinoExercicioService exercicios;
    private final TreinoRepository repository;
    private final ObjectMapper mapper;

    public FichaTreinoService(TreinoService treinos, TreinoExercicioService exercicios,
                             TreinoRepository repository, ObjectMapper mapper) {
        this.treinos = treinos;
        this.exercicios = exercicios;
        this.repository = repository;
        this.mapper = mapper;
    }

    @Transactional(readOnly = true, isolation = Isolation.REPEATABLE_READ)
    public FichaTreinoResponse consultar(Long treinoId, Authentication auth) {
        return ler(treinoId, auth);
    }

    @Transactional
    public Long criar(Long alunoId, FichaTreinoRequest ficha, Authentication auth) {
        validar(ficha, Map.of());
        if (ficha.exercicios().isEmpty()) {
            throw new IllegalArgumentException("Adicione ao menos um exercício à ficha");
        }

        var request = new TreinoCreateRequest();
        request.setNome(ficha.nome());
        request.setDescricao(ficha.descricao());
        request.setDiasSemana(ficha.diasSemana());
        request.setAtivo(ficha.ativo() == null || ficha.ativo());
        Long treinoId = treinos.criarTreino(alunoId, request, auth).getId();
        for (int i = 0; i < ficha.exercicios().size(); i++) {
            adicionar(treinoId, ficha.exercicios().get(i), i + 1, auth);
        }
        return treinoId;
    }

    @Transactional
    public Long atualizar(Long treinoId, FichaTreinoRequest ficha, Authentication auth) {
        // As operações anteriores de prescrição e início de execução usam o mesmo lock.
        repository.findByIdForUpdate(treinoId)
                .orElseThrow(() -> new NoSuchElementException("Treino não encontrado"));
        var atual = ler(treinoId, auth);
        if (ficha.versao() == null || ficha.versao().isBlank()) {
            throw new IllegalArgumentException("Versão da ficha é obrigatória");
        }
        if (!atual.versao().equals(ficha.versao())) {
            throw new IllegalStateException("A ficha foi alterada. Reabra a ficha para consultar a versão mais recente.");
        }

        var porId = atual.exercicios().stream()
                .collect(Collectors.toMap(TreinoExercicioResponse::getId, Function.identity()));
        var mantidos = validar(ficha, porId);
        var request = new TreinoUpdateRequest();
        request.setNome(ficha.nome());
        request.setDescricao(ficha.descricao());
        request.setDiasSemana(ficha.diasSemana());
        request.setAtivo(ficha.ativo() == null ? atual.treino().isAtivo() : ficha.ativo());
        treinos.atualizarTreino(treinoId, request, auth);

        for (var anterior : atual.exercicios()) {
            if (!mantidos.contains(anterior.getId())) {
                exercicios.desativarPrescricao(treinoId, anterior.getId(), auth);
            }
        }

        var ordemAtual = atual.exercicios().stream().filter(item -> mantidos.contains(item.getId())).toList();
        int ultimaOrdem = ordemAtual.stream().mapToInt(TreinoExercicioResponse::getOrdem).max().orElse(0);
        var ordemFinal = new ArrayList<Long>();
        boolean compacta = IntStream.range(0, ordemAtual.size()).allMatch(i -> ordemAtual.get(i).getOrdem() == i + 1);
        var idsAtuais = new ArrayList<>(ordemAtual.stream().map(TreinoExercicioResponse::getId).toList());
        for (var item : ficha.exercicios()) {
            if (item.id() == null) {
                var id = adicionar(treinoId, item, ++ultimaOrdem, auth);
                idsAtuais.add(id);
                ordemFinal.add(id);
            } else {
                atualizarPrescricao(treinoId, item, porId.get(item.id()), auth);
                ordemFinal.add(item.id());
            }
        }
        if (!compacta || !idsAtuais.equals(ordemFinal)) {
            reordenar(treinoId, ordemFinal, auth);
        }
        return treinoId;
    }

    private Set<Long> validar(FichaTreinoRequest ficha, Map<Long, TreinoExercicioResponse> anteriores) {
        if (ficha.diasSemana() == null || ficha.exercicios() == null) {
            throw new IllegalArgumentException("Informe os dias da semana e a lista completa de exercícios");
        }
        var ids = new HashSet<Long>();
        var catalogo = new HashSet<Long>();
        for (var item : ficha.exercicios()) {
            if (item == null || item.exercicioId() == null || !catalogo.add(item.exercicioId())) {
                throw new IllegalArgumentException("Selecione exercícios diferentes para a ficha");
            }
            if (item.id() != null) {
                var anterior = anteriores.get(item.id());
                if (anterior == null || !ids.add(item.id()) || !anterior.getExercicioId().equals(item.exercicioId())) {
                    throw new IllegalArgumentException("Prescrição inválida para esta ficha");
                }
            } else if (item.seriesPrescritas() == null) {
                throw new IllegalArgumentException("Informe as séries para cada novo exercício");
            }
        }
        return ids;
    }

    private Long adicionar(Long treinoId, FichaTreinoRequest.Item item, int ordem, Authentication auth) {
        var request = new TreinoExercicioCreateRequest();
        request.setExercicioId(item.exercicioId());
        request.setOrdem(ordem);
        request.setObservacoes(item.observacoes());
        request.setSeriesPrescritas(item.seriesPrescritas());
        return exercicios.adicionarExercicio(treinoId, request, auth).getId();
    }

    private void atualizarPrescricao(Long treinoId, FichaTreinoRequest.Item item,
                                     TreinoExercicioResponse anterior, Authentication auth) {
        var seriesAnteriores = anterior.getSeriesPrescritas().stream()
                .map(serie -> new SeriePrescritaRequest(serie.numeroSerie(), serie.repeticoes(), serie.carga()))
                .toList();
        var series = item.seriesPrescritas();
        if (series == null && !seriesAnteriores.isEmpty()) {
            throw new IllegalArgumentException("Envie a lista completa de séries prescritas");
        }
        if (Objects.equals(anterior.getObservacoes(), item.observacoes())
                && (series == null || mesmasSeries(series, seriesAnteriores))) {
            return;
        }

        var request = new TreinoExercicioUpdateRequest();
        request.setOrdem(anterior.getOrdem());
        request.setSeriesPlanejadas(anterior.getSeriesPlanejadas());
        request.setRepeticoesPlanejadas(anterior.getRepeticoesPlanejadas());
        request.setCargaPlanejada(anterior.getCargaPlanejada());
        request.setObservacoes(item.observacoes());
        request.setSeriesPrescritas(series);
        exercicios.atualizarPrescricao(treinoId, item.id(), request, auth);
    }

    private boolean mesmasSeries(List<SeriePrescritaRequest> series, List<SeriePrescritaRequest> anteriores) {
        return series.size() == anteriores.size() && IntStream.range(0, series.size()).allMatch(index -> {
            var nova = series.get(index);
            var anterior = anteriores.get(index);
            return nova != null && Objects.equals(nova.numeroSerie(), anterior.numeroSerie())
                    && Objects.equals(nova.repeticoes(), anterior.repeticoes())
                    && mesmaCarga(nova.carga(), anterior.carga());
        });
    }

    private boolean mesmaCarga(BigDecimal nova, BigDecimal anterior) {
        return nova == null ? anterior == null : anterior != null && nova.compareTo(anterior) == 0;
    }

    private void reordenar(Long treinoId, List<Long> ids, Authentication auth) {
        if (ids.isEmpty()) {
            return;
        }
        var itens = new ArrayList<TreinoExercicioOrdemItemRequest>();
        for (int i = 0; i < ids.size(); i++) {
            var item = new TreinoExercicioOrdemItemRequest();
            item.setTreinoExercicioId(ids.get(i));
            item.setOrdem(i + 1);
            itens.add(item);
        }
        var request = new TreinoExercicioReordenarRequest();
        request.setItens(itens);
        exercicios.reordenarExercicios(treinoId, request, auth);
    }

    private FichaTreinoResponse ler(Long treinoId, Authentication auth) {
        var treino = treinos.buscarTreinoPorId(treinoId, auth);
        var lista = exercicios.listarExercicios(treinoId, auth);
        try {
            var digest = MessageDigest.getInstance("SHA-256");
            var versao = HexFormat.of().formatHex(digest.digest(mapper.writeValueAsBytes(List.of(treino, lista))));
            return new FichaTreinoResponse(treino, lista, versao);
        } catch (NoSuchAlgorithmException | JsonProcessingException exception) {
            throw new IllegalStateException("Não foi possível calcular a versão da ficha", exception);
        }
    }
}
