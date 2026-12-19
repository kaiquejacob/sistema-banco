ALTER TABLE contas
    ADD COLUMN encerrada_em TIMESTAMP(6) WITHOUT TIME ZONE,
    ADD CONSTRAINT ck_contas_encerradas_saldo_zero CHECK (encerrada_em IS NULL OR saldo = 0);
