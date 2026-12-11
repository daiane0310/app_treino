ALTER TABLE treino_exercicios
    ADD CONSTRAINT uq_treino_exercicio_treino UNIQUE (treino_id, id);

CREATE TABLE midias_treino (
    chave UUID PRIMARY KEY,
    treino_id BIGINT NOT NULL REFERENCES treinos(id) ON DELETE CASCADE,
    treino_exercicio_id BIGINT,
    tipo VARCHAR(20) NOT NULL,
    tamanho BIGINT NOT NULL,
    CONSTRAINT fk_midia_prescricao FOREIGN KEY (treino_id, treino_exercicio_id)
        REFERENCES treino_exercicios(treino_id, id) ON DELETE CASCADE,
    CONSTRAINT ck_midia_formato CHECK (
        (tipo IN ('image/jpeg', 'image/png') AND tamanho BETWEEN 1 AND 3145728)
        OR (tipo = 'video/mp4' AND tamanho BETWEEN 1 AND 20971520)
    )
);

CREATE UNIQUE INDEX uk_midia_ficha ON midias_treino(treino_id)
    WHERE treino_exercicio_id IS NULL;

CREATE UNIQUE INDEX uk_midia_prescricao ON midias_treino(treino_exercicio_id)
    WHERE treino_exercicio_id IS NOT NULL;

CREATE TABLE midias_pendentes_remocao (
    chave UUID PRIMARY KEY,
    apos TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX ix_midias_pendentes_apos ON midias_pendentes_remocao(apos);

CREATE FUNCTION enfileirar_remocao_midia() RETURNS TRIGGER LANGUAGE plpgsql AS $$
BEGIN
    INSERT INTO midias_pendentes_remocao (chave, apos)
    VALUES (OLD.chave, CURRENT_TIMESTAMP + INTERVAL '1 hour')
    ON CONFLICT (chave) DO NOTHING;
    RETURN OLD;
END;
$$;

CREATE TRIGGER tg_midias_remocao
    AFTER DELETE ON midias_treino
    FOR EACH ROW EXECUTE FUNCTION enfileirar_remocao_midia();
