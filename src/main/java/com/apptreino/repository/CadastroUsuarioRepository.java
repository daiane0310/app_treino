package com.apptreino.repository;

import com.apptreino.model.TipoUsuario;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public class CadastroUsuarioRepository {

    private final JdbcTemplate jdbc;

    public CadastroUsuarioRepository(JdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    public Optional<Long> inserir(String nome, String email, String senhaHash, TipoUsuario tipo) {
        return jdbc.query("""
                INSERT INTO usuarios (nome, email, senha, tipo)
                VALUES (?, ?, ?, ?)
                ON CONFLICT (email) DO NOTHING
                RETURNING id
                """, (row, index) -> row.getLong("id"), nome, email, senhaHash, tipo.name())
                .stream().findFirst();
    }
}
