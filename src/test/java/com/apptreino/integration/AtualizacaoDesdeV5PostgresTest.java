package com.apptreino.integration;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;

import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

@EnabledIfEnvironmentVariable(named = "APP_TREINO_TEST_PG_PORT", matches = "[0-9]+")
class AtualizacaoDesdeV5PostgresTest {
    private static final String DATABASE = "app_treino_versao_teste";
    private static final String ROLE = "versao_test";
    private static final String SCHEMA = "atualizacao_v5";
    private static final String PASSWORD = "segredo-ficticio-teste";

    @Test
    void aplicaTodasAsMigracoesPendentesPreservandoDadosLegados() throws SQLException {
        String port = System.getenv("APP_TREINO_TEST_PG_PORT");
        String url = "jdbc:postgresql://127.0.0.1:" + port + "/" + DATABASE
                + "?sslmode=disable&currentSchema=" + SCHEMA;
        try (var conn = DriverManager.getConnection(url, ROLE, ""); var sql = conn.createStatement()) {
            try (var identity = sql.executeQuery("""
                    SELECT current_database(), current_user, host(inet_server_addr()), inet_server_port(),
                           to_regnamespace('atualizacao_v5') IS NULL
                    """)) {
                assertTrue(identity.next());
                assertEquals(DATABASE, identity.getString(1));
                assertEquals(ROLE, identity.getString(2));
                assertEquals("127.0.0.1", identity.getString(3));
                assertEquals(port, identity.getString(4));
                assertTrue(identity.getBoolean(5), "O schema de teste deve ser novo");
            }
            Flyway.configure().dataSource(url, ROLE, "").schemas(SCHEMA).target("5").load().migrate();
            try (var inserir = conn.prepareStatement("""
                    INSERT INTO usuarios (nome, email, senha, tipo) VALUES
                        ('Admin fictício','admin-upgrade@example.test',?,'ADMIN'),
                        ('Personal fictício','personal-upgrade@example.test',?,'PERSONAL'),
                        ('Aluno fictício','aluno-upgrade@example.test',?,'ALUNO')
                    """)) {
                String hash = new BCryptPasswordEncoder().encode(PASSWORD);
                for (int i = 1; i <= 3; i++) inserir.setString(i, hash);
                inserir.executeUpdate();
            }
            sql.execute("""
                    INSERT INTO vinculos_personal_aluno (personal_id,aluno_id,criado_em) VALUES (2,3,now());
                    INSERT INTO exercicios (nome,ativo,criado_em,atualizado_em) VALUES ('Cadeira',true,now(),now());
                    INSERT INTO treinos (nome,aluno_id,personal_id,ativo,criado_em,atualizado_em,dias_semana)
                        VALUES ('Ficha antiga',3,2,true,now(),now(),5);
                    INSERT INTO treino_exercicios (treino_id,exercicio_id,ordem,formato_prescricao,series_planejadas)
                        VALUES (1,1,1,'POR_SERIE',1);
                    INSERT INTO series_prescritas (treino_exercicio_id,numero_serie,repeticoes,carga)
                        VALUES (1,1,12,25);
                    INSERT INTO execucoes_treino (treino_id,aluno_id,treino_nome_snapshot,iniciado_em,finalizado_em,status)
                        VALUES (1,3,'Ficha antiga',now() - INTERVAL '1 minute',now(),'CONCLUIDO');
                    INSERT INTO execucoes_exercicio (execucao_treino_id,treino_exercicio_id,exercicio_id_snapshot,
                        exercicio_nome_snapshot,ordem_planejada,formato_prescricao)
                        VALUES (1,1,1,'Cadeira',1,'POR_SERIE');
                    INSERT INTO execucoes_series_prescritas
                        (execucao_exercicio_id,numero_serie,repeticoes_planejadas,carga_planejada)
                        VALUES (1,1,12,25);
                    INSERT INTO execucoes_series (execucao_exercicio_id,numero_serie,repeticoes,carga_utilizada,concluida)
                        VALUES (1,1,9,22,true);
                    """);
            var projecoes = colunasOriginais(sql);
            var antes = copiarDados(sql, projecoes);
            var flyway = Flyway.configure().dataSource(url, ROLE, "").schemas(SCHEMA).load();
            flyway.migrate();
            flyway.validate();
            var depois = copiarDados(sql, projecoes);
            // Compare valores em memória sem imprimir hashes ou dados da conta em falhas.
            for (String tabela : antes.keySet()) {
                assertTrue(antes.get(tabela).equals(depois.get(tabela)), tabela + " não preservou os dados da V5");
            }
        }
    }

    private Map<String, String> colunasOriginais(Statement sql) throws SQLException {
        Map<String, String> projecoes = new LinkedHashMap<>();
        try (var rows = sql.executeQuery("""
                SELECT table_name, string_agg(quote_ident(column_name), ', ' ORDER BY ordinal_position)
                  FROM information_schema.columns
                 WHERE table_schema = 'atualizacao_v5' AND table_name <> 'flyway_schema_history'
                 GROUP BY table_name
                """)) {
            while (rows.next()) projecoes.put(rows.getString(1), rows.getString(2));
        }
        assertEquals(10, projecoes.size());
        return projecoes;
    }

    private Map<String, String> copiarDados(Statement sql, Map<String, String> projecoes) throws SQLException {
        Map<String, String> copia = new LinkedHashMap<>();
        for (var tabela : projecoes.entrySet()) {
            String consulta = "SELECT json_agg(dados ORDER BY id) FROM (SELECT "
                    + tabela.getValue() + " FROM " + tabela.getKey() + ") dados";
            try (var rows = sql.executeQuery(consulta)) {
                assertTrue(rows.next());
                String dados = rows.getString(1);
                assertTrue(dados != null && !dados.isBlank(), "Fixture ausente na tabela " + tabela.getKey());
                copia.put(tabela.getKey(), dados);
            }
        }
        return copia;
    }
}
