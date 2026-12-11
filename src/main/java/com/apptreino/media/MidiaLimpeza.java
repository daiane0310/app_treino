package com.apptreino.media;

import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.io.IOException;
import java.util.UUID;

@Component
class MidiaLimpeza {
    private final JdbcTemplate jdbc;
    private final MidiaStorage storage;
    private final boolean habilitada;

    MidiaLimpeza(JdbcTemplate jdbc, MidiaStorage storage, @Value("${app.media.storage:disabled}") String modo) {
        this.jdbc = jdbc;
        this.storage = storage;
        this.habilitada = !"disabled".equals(modo);
    }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void reservar(UUID chave) {
        // Limpa um upload se a transação que o vincula falhar ou se o processo cair.
        jdbc.update("""
                INSERT INTO midias_pendentes_remocao(chave, apos)
                VALUES (?, CURRENT_TIMESTAMP + INTERVAL '1 hour')
                """, chave);
    }

    @Transactional
    @Scheduled(fixedDelayString = "${app.media.cleanup-delay-ms:600000}")
    public void limpar() {
        if (!habilitada) return;
        var chaves = jdbc.query("""
                SELECT chave FROM midias_pendentes_remocao
                WHERE apos <= CURRENT_TIMESTAMP ORDER BY apos LIMIT 10 FOR UPDATE SKIP LOCKED
                """, (linha, indice) -> linha.getObject("chave", UUID.class));
        for (UUID chave : chaves) {
            try {
                storage.excluir(chave);
                jdbc.update("DELETE FROM midias_pendentes_remocao WHERE chave = ?", chave);
            } catch (IOException exception) {
                LoggerFactory.getLogger(MidiaLimpeza.class).warn("Limpeza de mídia será tentada novamente");
                jdbc.update("""
                        UPDATE midias_pendentes_remocao SET apos = CURRENT_TIMESTAMP + INTERVAL '15 minutes'
                        WHERE chave = ?
                        """, chave);
            }
        }
    }
}
