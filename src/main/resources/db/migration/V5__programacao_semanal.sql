-- Zero representa um treino sem programação, inclusive os registros legados.
ALTER TABLE treinos ADD COLUMN dias_semana INTEGER NOT NULL DEFAULT 0
    CHECK (dias_semana BETWEEN 0 AND 127);
