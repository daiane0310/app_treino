ALTER TABLE vinculos_personal_aluno
    ADD COLUMN iniciado_em TIMESTAMPTZ,
    ADD COLUMN encerrado_em TIMESTAMPTZ,
    ADD COLUMN encerrado_por BIGINT REFERENCES usuarios (id),
    ADD COLUMN iniciado_por BIGINT REFERENCES usuarios (id),
    ADD COLUMN tipo_encerramento VARCHAR(20),
    ADD COLUMN motivo_encerramento VARCHAR(500),
    ADD CONSTRAINT ck_vinculos_periodo CHECK (encerrado_em IS NULL OR iniciado_em IS NULL OR encerrado_em > iniciado_em),
    ADD CONSTRAINT ck_vinculos_encerramento CHECK (
        (encerrado_em IS NULL AND encerrado_por IS NULL AND tipo_encerramento IS NULL AND motivo_encerramento IS NULL)
        OR (encerrado_em IS NOT NULL AND encerrado_por IS NOT NULL AND tipo_encerramento IS NOT NULL
            AND tipo_encerramento IN ('ENCERRAMENTO', 'TRANSFERENCIA', 'CORRECAO') AND motivo_encerramento IS NOT NULL));
-- Keep the invariant before replacing the legacy full-table uniqueness constraint.
CREATE UNIQUE INDEX uq_vinculos_aluno_ativo ON vinculos_personal_aluno (aluno_id) WHERE encerrado_em IS NULL;
DO $vinculos$
DECLARE
    tabela REGCLASS := 'vinculos_personal_aluno'::REGCLASS;
    coluna SMALLINT;
    restricao RECORD;
BEGIN
    SELECT attnum INTO STRICT coluna
    FROM pg_attribute
    WHERE attrelid = tabela AND attname = 'aluno_id' AND NOT attisdropped;

    FOR restricao IN SELECT conname FROM pg_constraint
        WHERE conrelid = tabela AND contype = 'u' AND conkey = ARRAY[coluna]
    LOOP
        EXECUTE format('ALTER TABLE %s DROP CONSTRAINT %I', tabela, restricao.conname);
    END LOOP;

    IF EXISTS (
        SELECT 1 FROM pg_index
        WHERE indrelid = tabela AND indisunique AND indnkeyatts = 1
          AND indkey[0] = coluna AND indpred IS NULL
    ) THEN
        RAISE EXCEPTION 'V10 encontrou índice único global independente sobre vinculos_personal_aluno.aluno_id; revise o banco antes de migrar';
    END IF;
END;
$vinculos$;
CREATE INDEX idx_vinculos_personal_aluno_periodos ON vinculos_personal_aluno (personal_id, aluno_id);
ALTER TABLE vinculos_personal_aluno ADD CONSTRAINT uq_vinculos_periodo_aluno_personal UNIQUE (id, aluno_id, personal_id);

ALTER TABLE treinos
    ADD COLUMN vinculo_periodo_id BIGINT,
    ADD CONSTRAINT fk_treinos_periodo_responsavel FOREIGN KEY (vinculo_periodo_id, aluno_id, personal_id)
        REFERENCES vinculos_personal_aluno (id, aluno_id, personal_id);
CREATE INDEX idx_treinos_vinculo_periodo ON treinos (vinculo_periodo_id);
