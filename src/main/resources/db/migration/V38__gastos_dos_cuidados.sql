SET LOCAL lock_timeout = '5s';

CREATE TABLE IF NOT EXISTS monitoramento.veiculo_cuidado_feito (
    id         uuid          NOT NULL DEFAULT uuidv7(),
    cuidado_id uuid          NOT NULL,
    data       date          NOT NULL,
    valor      numeric(12,2),
    criado_em  timestamptz   NOT NULL DEFAULT now(),
    CONSTRAINT veiculo_cuidado_feito_pkey PRIMARY KEY (id),
    CONSTRAINT veiculo_cuidado_feito_cuidado_id_fkey FOREIGN KEY (cuidado_id)
        REFERENCES monitoramento.veiculo_cuidado (id) ON DELETE CASCADE,
    CONSTRAINT veiculo_cuidado_feito_valor_nao_negativo CHECK (valor >= 0)
);
CREATE INDEX IF NOT EXISTS ix_veiculo_cuidado_feito_cuidado ON monitoramento.veiculo_cuidado_feito (cuidado_id, data);

INSERT INTO monitoramento.veiculo_cuidado_feito (cuidado_id, data)
SELECT c.id, c.feito_em
FROM monitoramento.veiculo_cuidado c
WHERE c.feito_em IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM monitoramento.veiculo_cuidado_feito f WHERE f.cuidado_id = c.id);

GRANT SELECT, INSERT, UPDATE, DELETE ON monitoramento.veiculo_cuidado_feito TO casa_app;

ALTER TABLE monitoramento.veiculo ADD COLUMN IF NOT EXISTS manual_url varchar(500)
    CONSTRAINT veiculo_manual_url_http CHECK (manual_url ~ '^https?://');
