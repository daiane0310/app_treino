package com.apptreino.integration;

import com.apptreino.repository.UsuarioRepository;
import com.apptreino.security.JwtService;
import com.apptreino.service.ContaEmail;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.event.ApplicationEvents;
import org.springframework.test.context.event.RecordApplicationEvents;
import static org.mockito.Mockito.when;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "jwt.secret=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA=",
        "app.cors.allowed-origins=http://127.0.0.1"
})
@AutoConfigureMockMvc
@RecordApplicationEvents
@EnabledIfEnvironmentVariable(named = "APP_TREINO_TEST_PG_PORT", matches = "[0-9]+")
class VersaoResultadosPostgresTest {
    private static final String USER = "versao_test";
    private static final String DATABASE = "app_treino_versao_teste";
    private static final String EXERCISE = "/execucoes/1/exercicios/1";

    @Autowired MockMvc http;
    @Autowired JdbcTemplate jdbc;
    @Autowired JwtService jwt;
    @Autowired UsuarioRepository usuarios;
    @Autowired ApplicationEvents eventos;
    @MockitoBean ContaEmail email;

    @BeforeEach
    void emailSimulado() {
        when(email.configurado()).thenReturn(true);
    }

    private static String url() {
        return "jdbc:postgresql://127.0.0.1:" + System.getenv("APP_TREINO_TEST_PG_PORT")
                + "/" + DATABASE + "?sslmode=disable";
    }

    private static Connection localDatabase() throws SQLException {
        return DriverManager.getConnection(url(), USER, "");
    }

    @DynamicPropertySource
    static void prepararV3(DynamicPropertyRegistry registry) throws SQLException {
        try (var conn = localDatabase(); var sql = conn.createStatement()) {
            try (var identity = sql.executeQuery("""
                    SELECT current_database(), host(inet_server_addr()), inet_server_port(), current_user,
                        (SELECT count(*) FROM information_schema.tables WHERE table_schema='public')
                    """)) {
                assertTrue(identity.next());
                assertEquals(DATABASE, identity.getString(1));
                assertEquals("127.0.0.1", identity.getString(2));
                assertEquals(System.getenv("APP_TREINO_TEST_PG_PORT"), identity.getString(3));
                assertEquals(USER, identity.getString(4));
                assertEquals(0, identity.getInt(5), "Use um banco descartável vazio");
            }
            Flyway.configure().dataSource(url(), USER, "").target("3").load().migrate();
            sql.execute("""
                    ALTER TABLE usuarios RENAME CONSTRAINT ukkfsp0s1tflm1cwlj8idhqsad0 TO usuarios_email_key;
                    ALTER TABLE vinculos_personal_aluno RENAME CONSTRAINT ukbp9ow5rgag2m3asi0gktnw1kd
                        TO "Regra legada aluno único";
                    INSERT INTO usuarios (nome,email,senha,tipo) VALUES
                        ('Personal','personal@example.test','teste','PERSONAL'),
                        ('Aluno','aluno@example.test','teste','ALUNO'),
                        ('Outro','outro@example.test','teste','ALUNO'),
                        ('Outra Personal','personal2@example.test','teste','PERSONAL'),
                        ('Admin','admin@example.test','teste','ADMIN');
                    INSERT INTO vinculos_personal_aluno (personal_id,aluno_id,criado_em)
                        VALUES (1,2,now());
                    INSERT INTO exercicios (nome,ativo,criado_em,atualizado_em)
                        VALUES ('Supino',true,now(),now());
                    INSERT INTO treinos (nome,aluno_id,personal_id,ativo,criado_em,atualizado_em)
                        VALUES ('Treino',2,1,true,now(),now());
                    INSERT INTO treino_exercicios (treino_id,exercicio_id,ordem)
                        VALUES (1,1,1);
                    INSERT INTO execucoes_treino (treino_id,aluno_id,treino_nome_snapshot,iniciado_em,status)
                        VALUES (1,2,'Treino',now(),'EM_ANDAMENTO');
                    INSERT INTO execucoes_exercicio (execucao_treino_id,treino_exercicio_id,exercicio_id_snapshot,
                        exercicio_nome_snapshot,ordem_planejada,duracao_segundos,observacoes_aluno)
                        VALUES (1,1,1,'Supino',1,60,'legado');
                    INSERT INTO execucoes_series_prescritas
                        (execucao_exercicio_id,numero_serie,repeticoes_planejadas,carga_planejada)
                        VALUES (1,1,12,25);
                    INSERT INTO execucoes_series (execucao_exercicio_id,numero_serie,repeticoes,carga_utilizada,concluida)
                        VALUES (1,1,9,22,true);
                    """);
        }
        registry.add("spring.datasource.url", VersaoResultadosPostgresTest::url);
        registry.add("spring.datasource.username", () -> USER);
        registry.add("spring.datasource.password", () -> "");
    }

    @Test
    void limitaConsultasEGravacoesAoPerfilETitularidade() throws Exception {
        String aluno = token("aluno@example.test");
        String outroAluno = token("outro@example.test");
        String personal = token("personal@example.test");
        String externo = token("personal2@example.test");
        String admin = token("admin@example.test");

        for (String caminho : List.of("/execucoes/1", "/treinos/1", "/treinos/1/exercicios")) {
            for (String autorizado : List.of(aluno, personal, admin)) {
                http.perform(get(caminho).header("Authorization", autorizado)).andExpect(status().isOk());
            }
            for (String proibido : List.of(outroAluno, externo)) {
                http.perform(get(caminho).header("Authorization", proibido)).andExpect(status().isForbidden());
            }
        }
        http.perform(get("/alunos/2/execucoes").header("Authorization", personal)).andExpect(status().isOk());
        http.perform(get("/alunos/2/execucoes").header("Authorization", externo)).andExpect(status().isForbidden());
        http.perform(get("/alunos/999999/execucoes").header("Authorization", externo)).andExpect(status().isForbidden());
        http.perform(get("/alunos/999999/execucoes").header("Authorization", admin)).andExpect(status().isNotFound());
        http.perform(get("/alunos/2/execucoes").header("Authorization", aluno)).andExpect(status().isForbidden());
        http.perform(get("/alunos/2/execucoes")).andExpect(status().isUnauthorized());

        assertEquals(403, salvar(personal, payload(0, 99)).getResponse().getStatus());
        assertEquals(403, salvar(admin, payload(0, 99)).getResponse().getStatus());
        http.perform(post("/personais/1/alunos/3").header("Authorization", aluno)).andExpect(status().isForbidden());
        http.perform(post("/personais/1/alunos/3").header("Authorization", externo)).andExpect(status().isForbidden());
        http.perform(post("/personais/999999/alunos/3").header("Authorization", externo)).andExpect(status().isForbidden());
        http.perform(post("/exercicios").header("Authorization", aluno)).andExpect(status().isForbidden());
    }

    @Test
    void cadastroConcorrenteDoMesmoEmailPreservaARestricaoDoBanco() throws Exception {
        String admin = token("admin@example.test");
        String cadastro = """
                {"nome":"Nova Conta","email":"novo@example.test","cpf":"28625587887","nascimento":"2000-01-10","tipo":"ALUNO"}
                """;
        var inicio = new CyclicBarrier(2);
        Callable<Integer> cadastrar = () -> {
            inicio.await(5, TimeUnit.SECONDS);
            return http.perform(post("/usuarios").header("Authorization", admin)
                            .contentType(MediaType.APPLICATION_JSON).content(cadastro))
                    .andExpect(jsonPath("$.senha").doesNotExist())
                    .andReturn().getResponse().getStatus();
        };
        try (var pool = Executors.newFixedThreadPool(2)) {
            var primeira = pool.submit(cadastrar);
            var segunda = pool.submit(cadastrar);
            assertEquals(List.of(201, 409), List.of(primeira.get(10, TimeUnit.SECONDS),
                    segunda.get(10, TimeUnit.SECONDS)).stream().sorted().toList());
        }
        assertEquals(1, jdbc.queryForObject(
                "SELECT count(*) FROM usuarios WHERE email = 'novo@example.test'", Integer.class));
    }

    @Test
    void separaConflitoDeEmailDeOutrasViolacoesDeIntegridade() throws Exception {
        String admin = token("admin@example.test");
        String modelo = """
                {"nome":"%s","email":"%s","cpf":"38477845875","nascimento":"2000-01-10","tipo":"ALUNO"}
                """;
        jdbc.execute("""
                ALTER TABLE usuarios
                ADD CONSTRAINT teste_nome_unico UNIQUE (nome),
                ADD CONSTRAINT teste_nome_reservado CHECK (nome <> 'Reservado')
                """);
        try {
            http.perform(post("/usuarios").header("Authorization", admin)
                            .contentType(MediaType.APPLICATION_JSON)
                            .content(modelo.formatted("Nome diferente", "admin@example.test")))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.erro").value("E-mail já cadastrado"));

            for (String nome : List.of("Admin", "Reservado")) {
                http.perform(post("/usuarios").header("Authorization", admin)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(modelo.formatted(nome, "email-livre@example.test")))
                        .andExpect(status().isInternalServerError())
                        .andExpect(jsonPath("$.erro").value("Não foi possível cadastrar o usuário"))
                        .andExpect(jsonPath("$.senha").doesNotExist());
            }
            assertEquals(0, jdbc.queryForObject(
                    "SELECT count(*) FROM usuarios WHERE email = 'email-livre@example.test'", Integer.class));
        } finally {
            jdbc.execute("ALTER TABLE usuarios DROP CONSTRAINT teste_nome_unico, DROP CONSTRAINT teste_nome_reservado");
        }
    }

    @Test
    void v6PreservaAsContasLegadasEOsHashes() {
        assertEquals(5, jdbc.queryForObject("""
                SELECT count(*) FROM usuarios
                WHERE id <= 5 AND senha = 'teste' AND status = 'ATIVA'
                  AND cpf IS NULL AND nascimento IS NULL AND versao_sessao = 0
                """, Integer.class));
    }

    @Test
    void conviteExpiradoNaoAtivaContaEReenvioFunciona() throws Exception {
        String admin = token("admin@example.test");
        var registro = http.perform(post("/usuarios").header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON).content("""
                                {"nome":"Pessoa Teste","email":"convite@example.test","cpf":"68179199916",
                                 "nascimento":"2000-01-10","tipo":"ALUNO"}
                                """))
                .andExpect(status().isCreated()).andReturn();
        long id = new com.fasterxml.jackson.databind.ObjectMapper().readTree(registro.getResponse().getContentAsString())
                .get("id").asLong();
        String expirado = eventos.stream(ContaEmail.Mensagem.class).reduce((a, b) -> b).orElseThrow().token();
        jdbc.update("UPDATE contas_links SET expira_em = NOW() - INTERVAL '1 second' WHERE usuario_id = ?", id);
        String pedido = """
                {"token":"%s","senha":"senha-conta-teste","confirmacao":"senha-conta-teste"}
                """;
        http.perform(post("/auth/primeiro-acesso").contentType(MediaType.APPLICATION_JSON).content(pedido.formatted(expirado)))
                .andExpect(status().isBadRequest());
        http.perform(post("/admin/usuarios/" + id + "/convite").header("Authorization", admin))
                .andExpect(status().isAccepted());
        String seguinte = eventos.stream(ContaEmail.Mensagem.class).reduce((a, b) -> b).orElseThrow().token();
        assertNotEquals(expirado, seguinte);
        var barreira = new CyclicBarrier(2);
        Callable<Integer> ativar = () -> {
            barreira.await(5, TimeUnit.SECONDS);
            return http.perform(post("/auth/primeiro-acesso").contentType(MediaType.APPLICATION_JSON).content(pedido.formatted(seguinte)))
                    .andReturn().getResponse().getStatus();
        };
        try (var pool = Executors.newFixedThreadPool(2)) {
            var primeira = pool.submit(ativar);
            var segunda = pool.submit(ativar);
            assertEquals(List.of(200, 400), List.of(primeira.get(10, TimeUnit.SECONDS),
                    segunda.get(10, TimeUnit.SECONDS)).stream().sorted().toList());
        }
    }

    @Test
    void consultasAdministrativasFiltramEPaginamSemExporSenhas() throws Exception {
        String admin = token("admin@example.test");
        http.perform(get("/admin/resumo").header("Authorization", admin)).andExpect(status().isOk())
                .andExpect(jsonPath("$.alunos").isNumber())
                .andExpect(jsonPath("$.personais").isNumber())
                .andExpect(jsonPath("$.vinculos").isNumber());
        http.perform(get("/admin/usuarios").param("tipo", "PERSONAL").param("tamanho", "1")
                        .header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.totalItens").value(2))
                .andExpect(jsonPath("$.totalPaginas").value(2)).andExpect(jsonPath("$.itens.length()").value(1))
                .andExpect(jsonPath("$.itens[0].tipo").value("PERSONAL"))
                .andExpect(jsonPath("$.itens[0].senha").doesNotExist());
        http.perform(get("/admin/usuarios").param("busca", "ALUNO@EXAMPLE").param("tipo", "ALUNO")
                        .header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.itens[0].id").value(2));
        http.perform(get("/admin/usuarios").param("busca", "Aluno").param("semVinculo", "true")
                        .header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.itens").isEmpty());
        http.perform(get("/admin/usuarios/2").header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.nome").value("Aluno"))
                .andExpect(jsonPath("$.senha").doesNotExist());
        http.perform(get("/admin/usuarios/999999").header("Authorization", admin)).andExpect(status().isNotFound());
        http.perform(get("/admin/usuarios").param("tamanho", "101").header("Authorization", admin)).andExpect(status().isBadRequest());
        http.perform(get("/admin/usuarios").param("tipo", "INVÁLIDO").header("Authorization", admin)).andExpect(status().isBadRequest());
        http.perform(get("/admin/vinculos").param("busca", "ALUNO@EXAMPLE").header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.itens[0].alunoId").value(2));
    }

    @Test
    void gravaVinculoApenasComoAdminEResolveConcorrencia() throws Exception {
        String admin = token("admin@example.test");
        String personal = token("personal@example.test");
        http.perform(post("/personais/1/alunos/3").header("Authorization", personal)).andExpect(status().isForbidden());
        http.perform(post("/personais/2/alunos/3").header("Authorization", admin)).andExpect(status().isBadRequest());
        http.perform(post("/personais/1/alunos/4").header("Authorization", admin)).andExpect(status().isBadRequest());
        var inicio = new CyclicBarrier(2);
        try (var pool = Executors.newFixedThreadPool(2)) {
            var primeiro = pool.submit(() -> criarVinculoConcorrente(admin, 1, inicio));
            var segundo = pool.submit(() -> criarVinculoConcorrente(admin, 4, inicio));
            assertEquals(List.of(201, 409), List.of(primeiro.get(10, TimeUnit.SECONDS),
                    segundo.get(10, TimeUnit.SECONDS)).stream().sorted().toList());
        }
        assertEquals(1, jdbc.queryForObject("SELECT count(*) FROM vinculos_personal_aluno WHERE aluno_id=3", Integer.class));
        http.perform(post("/personais/1/alunos/3").header("Authorization", admin)).andExpect(status().isConflict());
    }

    private int criarVinculoConcorrente(String admin, long personal, CyclicBarrier inicio) throws Exception {
        inicio.await(5, TimeUnit.SECONDS);
        return http.perform(post("/personais/{personal}/alunos/3", personal).header("Authorization", admin))
                .andReturn().getResponse().getStatus();
    }

    @Test
    void apenasAdminGerenciaCatalogoEPrescricaoContinuaVendoExercicioExistente() throws Exception {
        String admin = token("admin@example.test");
        String personal = token("personal@example.test");
        String aluno = token("aluno@example.test");
        for (String path : List.of("/admin/resumo", "/admin/usuarios", "/admin/usuarios/2", "/admin/vinculos", "/admin/exercicios")) {
            http.perform(get(path)).andExpect(status().isUnauthorized());
            for (String perfil : List.of(personal, aluno)) {
                http.perform(get(path).header("Authorization", perfil)).andExpect(status().isForbidden());
            }
        }
        String exercicio = """
                {"nome":"Remada administrativa","descricao":"Descrição fictícia","ativo":false}
                """;
        for (String perfil : List.of(personal, aluno)) {
            http.perform(post("/exercicios").header("Authorization", perfil).contentType(MediaType.APPLICATION_JSON)
                    .content(exercicio)).andExpect(status().isForbidden());
            http.perform(put("/exercicios/1").header("Authorization", perfil).contentType(MediaType.APPLICATION_JSON)
                    .content(exercicio)).andExpect(status().isForbidden());
        }
        http.perform(post("/exercicios").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content("{}")).andExpect(status().isBadRequest());
        http.perform(post("/exercicios").header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content(exercicio)).andExpect(status().isCreated()).andExpect(jsonPath("$.ativo").value(false));
        long id = jdbc.queryForObject("SELECT id FROM exercicios WHERE nome='Remada administrativa'", Long.class);
        http.perform(get("/admin/exercicios").param("busca", "fictícia").param("ativo", "false").header("Authorization", admin))
                .andExpect(status().isOk()).andExpect(jsonPath("$.itens[0].id").value(id));
        http.perform(get("/exercicios").header("Authorization", personal)).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + id + ")]").isEmpty());
        http.perform(put("/exercicios/{id}", id).header("Authorization", admin).contentType(MediaType.APPLICATION_JSON)
                .content(exercicio.replace("false", "true"))).andExpect(status().isOk()).andExpect(jsonPath("$.ativo").value(true));
        http.perform(get("/exercicios").header("Authorization", personal)).andExpect(status().isOk())
                .andExpect(jsonPath("$[?(@.id == " + id + ")]").isNotEmpty());
        http.perform(get("/treinos/1/exercicios").header("Authorization", personal)).andExpect(status().isOk())
                .andExpect(jsonPath("$[0].exercicioId").value(1));
    }

    @Test
    void acompanhamentoUsaFiltrosEscopoEResultadosPersistidos() throws Exception {
        String aluno = token("aluno@example.test");
        String personal = token("personal@example.test");
        String externo = token("personal2@example.test");
        String admin = token("admin@example.test");
        String propio = "/alunos/me/acompanhamento";
        String alunoDoPersonal = "/alunos/2/acompanhamento";
        http.perform(get(propio + "/historico").param("treino", "1").header("Authorization", aluno))
                .andExpect(status().isOk()).andExpect(jsonPath("$.itens[0].id").value(1));
        http.perform(get(propio + "/historico").param("inicio", "2099-01-01T00:00:00Z")
                        .header("Authorization", aluno))
                .andExpect(status().isOk()).andExpect(jsonPath("$.itens").isEmpty());
        http.perform(get(alunoDoPersonal + "/historico").param("pagina", "-1").header("Authorization", personal))
                .andExpect(status().isBadRequest());
        for (String path : List.of("/historico", "/exercicios", "/evolucao")) {
            http.perform(get(alunoDoPersonal + path).header("Authorization", externo)).andExpect(status().isForbidden());
            http.perform(get(alunoDoPersonal + path).header("Authorization", aluno)).andExpect(status().isForbidden());
            http.perform(get(alunoDoPersonal + path).header("Authorization", admin)).andExpect(status().isOk());
        }
        // Uma prescrição de outro Personal e outra anterior ao vínculo ficam fora de todo o escopo.
        jdbc.execute("""
                INSERT INTO treinos (id,nome,aluno_id,personal_id,ativo,criado_em,atualizado_em) VALUES
                    (901,'De outro Personal',2,4,true,now(),now()),
                    (902,'Anterior ao vínculo',2,1,true,'2000-01-01','2000-01-01');
                INSERT INTO execucoes_treino
                    (id,treino_id,aluno_id,treino_nome_snapshot,iniciado_em,finalizado_em,status) VALUES
                    (901,901,2,'Outro Personal',now()-interval '1 hour',now(),'CONCLUIDO'),
                    (902,902,2,'Anterior ao vínculo',now()-interval '1 hour',now(),'CONCLUIDO')
                """);
        try {
            http.perform(get(alunoDoPersonal + "/historico").param("treino", "901").header("Authorization", personal))
                    .andExpect(status().isOk()).andExpect(jsonPath("$.itens").isEmpty());
            for (int id : List.of(901, 902)) {
                http.perform(get("/execucoes/" + id).header("Authorization", personal)).andExpect(status().isForbidden());
                http.perform(get("/execucoes/" + id).header("Authorization", aluno)).andExpect(status().isOk());
            }
        } finally {
            jdbc.execute("DELETE FROM execucoes_treino WHERE id IN (901,902); DELETE FROM treinos WHERE id IN (901,902)");
        }
    }

    @Test
    void programaSemanaEExcluiApenasTreinoSemHistorico() throws Exception {
        String personal = token("personal@example.test");
        String aluno = token("aluno@example.test");
        var criado = http.perform(post("/alunos/2/treinos").header("Authorization", personal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"nome":"Semana teste","ativo":true,"diasSemana":["MONDAY","FRIDAY"]}
                            """))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.diasSemana[1]").value("FRIDAY"))
                .andReturn();
        var json = new com.fasterxml.jackson.databind.ObjectMapper();
        long id = json.readTree(criado.getResponse().getContentAsString()).get("id").asLong();
        http.perform(put("/treinos/{id}", id).header("Authorization", personal).contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nome\":\"Semana teste\",\"ativo\":false}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.diasSemana[0]").value("MONDAY"));
        http.perform(post("/treinos/{id}/exercicios", id).header("Authorization", personal)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                            {"exercicioId":1,"ordem":1,"seriesPrescritas":[{"numeroSerie":1,"repeticoes":10,"carga":20}]}
                            """))
                .andExpect(status().isCreated());
        http.perform(delete("/treinos/{id}", id).header("Authorization", aluno)).andExpect(status().isForbidden());
        http.perform(delete("/treinos/1").header("Authorization", personal)).andExpect(status().isConflict());
        http.perform(delete("/treinos/{id}", id).header("Authorization", personal)).andExpect(status().isNoContent());
        http.perform(get("/treinos/{id}", id).header("Authorization", personal)).andExpect(status().isNotFound());
    }

    @Test
    void migracaoDeCatalogoMantemExercicioLegadoNoCatalogoGeral() {
        assertEquals(Boolean.TRUE, jdbc.queryForObject(
                "SELECT success FROM flyway_schema_history WHERE version = '7'", Boolean.class));
        assertEquals(Boolean.TRUE, jdbc.queryForObject(
                "SELECT personal_id IS NULL FROM exercicios WHERE id = 1", Boolean.class));
    }

    @Test
    void migraLegadoEImpedePerdaDeResultadosConcorrentes() throws Exception {
        String aluno = token("aluno@example.test");
        String outro = token("outro@example.test");
        assertEquals(List.of("1", "2", "3", "4", "5", "10"), jdbc.queryForList(
                """
                SELECT version FROM flyway_schema_history
                WHERE success AND version IN ('1', '2', '3', '4', '5', '10') ORDER BY installed_rank
                """, String.class));
        http.perform(get("/execucoes/1").header("Authorization", aluno))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exercicios[0].versaoResultados").value(0))
                .andExpect(jsonPath("$.exercicios[0].series[0].repeticoes").value(9))
                .andExpect(jsonPath("$.exercicios[0].series[0].cargaUtilizada").value(22))
                .andExpect(jsonPath("$.exercicios[0].duracaoSegundos").value(60))
                .andExpect(jsonPath("$.exercicios[0].observacoesAluno").value("legado"));
        assertEquals(400, salvar(aluno, "{}").getResponse().getStatus());
        assertEquals(400, salvar(aluno, "{\"versaoEsperada\":null}").getResponse().getStatus());
        assertEquals(403, salvar(outro, payload(0, 99)).getResponse().getStatus());
        assertEquals(400, salvar(aluno, payload(0, -1)).getResponse().getStatus());
        conferirBanco(0, 9, "legado");

        int vencedor;
        try (var pool = Executors.newFixedThreadPool(2); var gate = localDatabase()) {
            gate.setAutoCommit(false);
            try (var sql = gate.createStatement()) {
                sql.execute("SELECT id FROM execucoes_exercicio WHERE id=1 FOR NO KEY UPDATE");
                var primeira = pool.submit(() -> salvar(aluno, payload(0, 10)));
                var segunda = pool.submit(() -> salvar(aluno, payload(0, 11)));
                try {
                    aguardarDuasAtualizacoesBloqueadas();
                } finally {
                    gate.rollback();
                }
                var a = primeira.get(10, TimeUnit.SECONDS);
                var b = segunda.get(10, TimeUnit.SECONDS);
                assertEquals(List.of(200, 409), List.of(a.getResponse().getStatus(), b.getResponse().getStatus())
                        .stream().sorted().toList());
                vencedor = a.getResponse().getStatus() == 200 ? 10 : 11;
                var resposta = vencedor == 10 ? a : b;
                jsonPath("$.versaoResultados").value(1).match(resposta);
            }
        }
        assertEquals(409, salvar(aluno, payload(0, 99)).getResponse().getStatus());
        conferirBanco(1, vencedor, "atualizado");
        var novo = salvar(aluno, payload(1, vencedor));
        assertEquals(200, novo.getResponse().getStatus());
        jsonPath("$.versaoResultados").value(2).match(novo);
        var simultaneo = new CyclicBarrier(2);
        Callable<Integer> finalizar = () -> {
            simultaneo.await(5, TimeUnit.SECONDS);
            return http.perform(post("/execucoes/1/finalizar").header("Authorization", aluno))
                    .andReturn().getResponse().getStatus();
        };
        try (var pool = Executors.newFixedThreadPool(2)) {
            var primeira = pool.submit(finalizar);
            var segunda = pool.submit(finalizar);
            assertEquals(List.of(200, 409), List.of(primeira.get(10, TimeUnit.SECONDS),
                    segunda.get(10, TimeUnit.SECONDS)).stream().sorted().toList());
        }
        assertEquals(409, salvar(aluno, payload(2, 99)).getResponse().getStatus());
        conferirBanco(2, vencedor, "atualizado");
    }

    @Test
    void descartaSomenteSessaoDoAlunoEPreservaSnapshotResultadoEIndicadores() throws Exception {
        String aluno = token("aluno@example.test");
        String outro = token("outro@example.test");
        String personal = token("personal@example.test");
        String admin = token("admin@example.test");
        jdbc.execute("""
                INSERT INTO treinos (id,nome,aluno_id,personal_id,ativo,criado_em,atualizado_em)
                    VALUES (930,'Treino para descartar',2,1,true,now(),now());
                INSERT INTO treino_exercicios (id,treino_id,exercicio_id,ordem) VALUES (930,930,1,1);
                INSERT INTO execucoes_treino (id,treino_id,aluno_id,treino_nome_snapshot,iniciado_em,status)
                    VALUES (930,930,2,'Treino para descartar',now()-interval '1 hour','EM_ANDAMENTO'),
                           (931,930,2,'Treino para descartar',now()-interval '1 hour','EM_ANDAMENTO'),
                           (932,930,2,'Treino para descartar',now()-interval '1 hour','EM_ANDAMENTO');
                INSERT INTO execucoes_exercicio (id,execucao_treino_id,treino_exercicio_id,exercicio_id_snapshot,
                    exercicio_nome_snapshot,ordem_planejada) VALUES (930,930,930,1,'Supino',1), (932,932,930,1,'Supino',1);
                INSERT INTO execucoes_series_prescritas
                    (execucao_exercicio_id,numero_serie,repeticoes_planejadas,carga_planejada) VALUES (930,1,12,25);
                """);
        try {
            String descartar = "/execucoes/930/descartar";
            http.perform(post(descartar)).andExpect(status().isUnauthorized());
            for (String proibido : List.of(outro, personal, admin)) {
                http.perform(post(descartar).header("Authorization", proibido)).andExpect(status().isForbidden());
            }
            String resultado = "/execucoes/930/exercicios/930";
            http.perform(put(resultado).header("Authorization", aluno).contentType(MediaType.APPLICATION_JSON)
                    .content(payload(0, 14))).andExpect(status().isOk());
            for (int tentativa = 0; tentativa < 2; tentativa++) {
                http.perform(post(descartar).header("Authorization", aluno)).andExpect(status().isOk())
                        .andExpect(jsonPath("$.status").value("CANCELADO"))
                        .andExpect(jsonPath("$.duracaoSegundos").isEmpty());
            }
            http.perform(put(resultado).header("Authorization", aluno).contentType(MediaType.APPLICATION_JSON)
                    .content(payload(1, 99))).andExpect(status().isConflict());
            http.perform(post("/execucoes/930/finalizar").header("Authorization", aluno))
                    .andExpect(status().isConflict());
            http.perform(get("/execucoes/930").header("Authorization", aluno)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.exercicios[0].series[0].repeticoes").value(14))
                    .andExpect(jsonPath("$.exercicios[0].seriesPrescritasSnapshot[0].repeticoesPlanejadas").value(12));
            http.perform(get("/alunos/me/acompanhamento/evolucao").param("exercicio", "1")
                    .header("Authorization", aluno)).andExpect(status().isOk())
                    .andExpect(jsonPath("$.resultados.itens[?(@.execucaoId == 930)]").isEmpty());

            var inicio = new CyclicBarrier(2);
            try (var pool = Executors.newFixedThreadPool(2)) {
                Callable<Integer> descarte = () -> executarSimultaneamente(inicio, aluno, "/execucoes/931/descartar");
                Callable<Integer> fim = () -> executarSimultaneamente(inicio, aluno, "/execucoes/931/finalizar");
                var primeira = pool.submit(descarte);
                var segunda = pool.submit(fim);
                assertEquals(List.of(200, 409), List.of(primeira.get(10, TimeUnit.SECONDS),
                        segunda.get(10, TimeUnit.SECONDS)).stream().sorted().toList());
                if (segunda.get() == 200) {
                    assertTrue(jdbc.queryForObject("SELECT duracao_segundos FROM execucoes_treino WHERE id=931",
                            Long.class) >= 3600);
                }
            }
            var iniciarSalvamento = new CyclicBarrier(2);
            try (var pool = Executors.newFixedThreadPool(2)) {
                var descarte = pool.submit(() -> executarSimultaneamente(iniciarSalvamento, aluno, "/execucoes/932/descartar"));
                var salvamento = pool.submit(() -> {
                    iniciarSalvamento.await(5, TimeUnit.SECONDS);
                    return http.perform(put("/execucoes/932/exercicios/932").header("Authorization", aluno)
                                    .contentType(MediaType.APPLICATION_JSON).content(payload(0, 15)))
                            .andReturn().getResponse().getStatus();
                });
                assertEquals(200, descarte.get(10, TimeUnit.SECONDS));
                int status = salvamento.get(10, TimeUnit.SECONDS);
                assertTrue(status == 200 || status == 409);
                long gravacoes = status == 200 ? 1L : 0L;
                assertEquals(gravacoes, jdbc.queryForObject(
                        "SELECT versao_resultados FROM execucoes_exercicio WHERE id=932", Long.class));
                assertEquals(gravacoes, jdbc.queryForObject(
                        "SELECT count(*) FROM execucoes_series WHERE execucao_exercicio_id=932", Long.class));
            }
            http.perform(post("/treinos/930/execucoes").header("Authorization", aluno))
                    .andExpect(status().isCreated()).andExpect(jsonPath("$.status").value("EM_ANDAMENTO"));
        } finally {
            jdbc.execute("""
                    DELETE FROM execucoes_series WHERE execucao_exercicio_id IN
                        (SELECT x.id FROM execucoes_exercicio x JOIN execucoes_treino e ON e.id=x.execucao_treino_id WHERE e.treino_id=930);
                    DELETE FROM execucoes_series_prescritas WHERE execucao_exercicio_id IN
                        (SELECT x.id FROM execucoes_exercicio x JOIN execucoes_treino e ON e.id=x.execucao_treino_id WHERE e.treino_id=930);
                    DELETE FROM execucoes_exercicio WHERE execucao_treino_id IN (SELECT id FROM execucoes_treino WHERE treino_id=930);
                    DELETE FROM execucoes_treino WHERE treino_id=930;
                    DELETE FROM treino_exercicios WHERE treino_id=930;
                    DELETE FROM treinos WHERE id=930;
                    """);
        }
    }

    private int executarSimultaneamente(CyclicBarrier inicio, String aluno, String rota) throws Exception {
        inicio.await(5, TimeUnit.SECONDS);
        return http.perform(post(rota).header("Authorization", aluno)).andReturn().getResponse().getStatus();
    }

    @Test
    void transfereSemExporResultadosDeOutroPeriodoEProtegeCorrecoesComHistorico() throws Exception {
        Long idAluno = jdbc.queryForObject("""
                INSERT INTO usuarios (nome,email,senha,tipo)
                VALUES ('Aluno de transferência','transferencia@example.test','teste','ALUNO') RETURNING id
                """, Long.class);
        String aluno = token("transferencia@example.test");
        String admin = token("admin@example.test");
        String anterior = token("personal@example.test");
        String novo = token("personal2@example.test");
        http.perform(post("/personais/1/alunos/{id}", idAluno)
                .header("Authorization", admin)).andExpect(status().isCreated());
        Long periodo = jdbc.queryForObject("""
                SELECT id FROM vinculos_personal_aluno WHERE aluno_id = ? AND encerrado_em IS NULL
                """, Long.class, idAluno);
        String nome = "{\"nome\":\"Treino do período\",\"ativo\":true}";
        http.perform(post("/alunos/{id}/treinos", idAluno).header("Authorization", anterior)
                .contentType(MediaType.APPLICATION_JSON).content(nome)).andExpect(status().isCreated());

        Long treino = jdbc.queryForObject("""
                SELECT id FROM treinos WHERE vinculo_periodo_id = ?
                """, Long.class, periodo);
        String base = "/treinos/" + treino;
        http.perform(post(base + "/exercicios").header("Authorization", anterior)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"exercicioId":1,"ordem":1,"seriesPrescritas":[{"numeroSerie":1,"repeticoes":10,"carga":11}]}
                        """)).andExpect(status().isCreated());

        http.perform(post(base + "/execucoes").header("Authorization", aluno)).andExpect(status().isCreated());
        Long concluida = jdbc.queryForObject("SELECT max(id) FROM execucoes_treino WHERE treino_id = ?", Long.class, treino);
        http.perform(post("/execucoes/{id}/finalizar", concluida).header("Authorization", aluno))
                .andExpect(status().isOk());
        http.perform(post(base + "/execucoes").header("Authorization", aluno)).andExpect(status().isCreated());
        Long atravessada = jdbc.queryForObject("SELECT max(id) FROM execucoes_treino WHERE treino_id = ?", Long.class, treino);

        String alteracoes = "/admin/vinculos/" + periodo + "/alteracoes";
        String correcao = "{\"operacao\":\"CORRECAO\",\"personalId\":4,\"motivo\":\"Cadastro incorreto\"}";
        http.perform(post(alteracoes).header("Authorization", anterior)
                .contentType(MediaType.APPLICATION_JSON).content(correcao)).andExpect(status().isForbidden());
        http.perform(post(alteracoes).header("Authorization", admin)
                .contentType(MediaType.APPLICATION_JSON).content(correcao)).andExpect(status().isConflict());
        var fichaAtual = new com.fasterxml.jackson.databind.ObjectMapper().readTree(
                http.perform(get(base + "/ficha").header("Authorization", anterior))
                        .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray());
        String ficha = """
                {"nome":"Treino revisado","diasSemana":[],"versao":"%s","exercicios":[
                    {"id":%d,"exercicioId":1,"seriesPrescritas":[{"numeroSerie":1,"repeticoes":10,"carga":11}]}
                ]}
                """.formatted(fichaAtual.path("versao").asText(), fichaAtual.path("exercicios").path(0).path("id").asLong());
        CyclicBarrier largada = new CyclicBarrier(2);
        try (var executor = Executors.newFixedThreadPool(2)) {
            var transferir = executor.submit(() -> {
                largada.await(10, TimeUnit.SECONDS);
                return http.perform(post(alteracoes).header("Authorization", admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"operacao":"TRANSFERENCIA","personalId":4,"motivo":"Mudança solicitada"}
                                """)).andReturn().getResponse().getStatus();
            });
            var editar = executor.submit(() -> {
                largada.await(10, TimeUnit.SECONDS);
                return http.perform(put(base + "/ficha").header("Authorization", anterior)
                        .contentType(MediaType.APPLICATION_JSON).content(ficha)).andReturn().getResponse().getStatus();
            });
            assertEquals(204, transferir.get(15, TimeUnit.SECONDS));
            assertTrue(List.of(200, 403, 409).contains(editar.get(15, TimeUnit.SECONDS)));
        }
        assertEquals(2, jdbc.queryForObject("SELECT count(*) FROM vinculos_personal_aluno WHERE aluno_id = ?",
                Integer.class, idAluno));
        assertEquals(Boolean.TRUE, jdbc.queryForObject("""
                SELECT a.encerrado_em = b.iniciado_em AND a.encerrado_por = 5 AND b.iniciado_por = 5
                FROM vinculos_personal_aluno a JOIN vinculos_personal_aluno b ON b.aluno_id = a.aluno_id
                WHERE a.id = ? AND b.encerrado_em IS NULL
                """, Boolean.class, periodo));

        http.perform(get(base + "/ficha").header("Authorization", anterior))
                .andExpect(status().isOk()).andExpect(jsonPath("$.treino.editavel").value(false));
        http.perform(get(base + "/ficha").header("Authorization", novo)).andExpect(status().isForbidden());
        http.perform(put(base).header("Authorization", anterior).contentType(MediaType.APPLICATION_JSON)
                .content(nome)).andExpect(status().isForbidden());
        http.perform(get("/execucoes/{id}", concluida).header("Authorization", anterior)).andExpect(status().isOk());
        http.perform(get("/execucoes/{id}", concluida).header("Authorization", novo)).andExpect(status().isForbidden());
        http.perform(post("/execucoes/{id}/finalizar", atravessada).header("Authorization", aluno))
                .andExpect(status().isOk());
        http.perform(get("/execucoes/{id}", atravessada).header("Authorization", aluno)).andExpect(status().isOk());
        http.perform(get("/execucoes/{id}", atravessada).header("Authorization", anterior)).andExpect(status().isForbidden());
        String historico = "/alunos/" + idAluno + "/acompanhamento/historico";
        http.perform(get(historico).header("Authorization", anterior))
                .andExpect(status().isOk()).andExpect(jsonPath("$.itens.length()").value(1));
        http.perform(get(historico).header("Authorization", novo))
                .andExpect(status().isOk()).andExpect(jsonPath("$.itens.length()").value(0));
        http.perform(get("/personais/me/antigos-alunos").header("Authorization", anterior))
                .andExpect(status().isOk()).andExpect(jsonPath("$[0].email").doesNotExist());
    }

    private void aguardarDuasAtualizacoesBloqueadas() throws InterruptedException {
        long limite = System.nanoTime() + TimeUnit.SECONDS.toNanos(5);
        do {
            int esperando = jdbc.queryForObject("""
                    SELECT count(*) FROM pg_stat_activity
                    WHERE datname=current_database() AND wait_event_type='Lock'
                      AND query LIKE 'update execucoes_exercicio%versao_resultados%'
                    """, Integer.class);
            if (esperando == 2) return;
            Thread.sleep(25);
        } while (System.nanoTime() < limite);
        fail("As duas requisições deveriam alcançar a atualização condicional simultaneamente");
    }

    private void conferirBanco(long versao, int repeticoes, String observacoes) {
        assertEquals(versao, jdbc.queryForObject("SELECT versao_resultados FROM execucoes_exercicio WHERE id=1", Long.class));
        assertEquals(observacoes, jdbc.queryForObject("SELECT observacoes_aluno FROM execucoes_exercicio WHERE id=1", String.class));
        assertEquals(List.of(repeticoes), jdbc.queryForList(
                "SELECT repeticoes FROM execucoes_series WHERE execucao_exercicio_id=1", Integer.class));
        assertEquals(List.of(12), jdbc.queryForList(
                "SELECT repeticoes_planejadas FROM execucoes_series_prescritas WHERE execucao_exercicio_id=1", Integer.class));
    }

    private String token(String email) {
        return "Bearer " + jwt.gerarToken(usuarios.findByEmail(email).orElseThrow());
    }

    private MvcResult salvar(String token, String json) throws Exception {
        return http.perform(put(EXERCISE).header("Authorization", token)
                .contentType("application/json").content(json)).andReturn();
    }

    private String payload(long versao, int repeticoes) {
        return """
                {"versaoEsperada":%d,"duracaoSegundos":61,"observacoesAluno":"atualizado",
                 "series":[{"numeroSerie":1,"repeticoes":%d,"cargaUtilizada":22,"concluida":true}]}
                """.formatted(versao, repeticoes);
    }
}
