SET LOCAL lock_timeout = '5s';

CREATE TABLE IF NOT EXISTS monitoramento.veiculo_cuidado (
    id            uuid         NOT NULL DEFAULT uuidv7(),
    veiculo_id    uuid         NOT NULL,
    tipo          varchar(15)  NOT NULL,
    nome          varchar(60),
    proxima_data  date,
    proxima_km    integer,
    feito_em      date,
    criado_em     timestamptz  NOT NULL DEFAULT now(),
    atualizado_em timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT veiculo_cuidado_pkey PRIMARY KEY (id),
    CONSTRAINT veiculo_cuidado_veiculo_id_fkey FOREIGN KEY (veiculo_id)
        REFERENCES monitoramento.veiculo (id) ON DELETE CASCADE,
    CONSTRAINT veiculo_cuidado_tipo_valido CHECK (tipo IN ('IPVA', 'LICENCIAMENTO', 'SEGURO', 'REVISAO', 'OUTRO')),
    CONSTRAINT veiculo_cuidado_outro_com_nome CHECK (tipo <> 'OUTRO' OR nome IS NOT NULL),
    CONSTRAINT veiculo_cuidado_km_so_na_revisao CHECK (proxima_km IS NULL OR (tipo = 'REVISAO' AND proxima_km > 0))
);
CREATE INDEX IF NOT EXISTS ix_veiculo_cuidado_veiculo ON monitoramento.veiculo_cuidado (veiculo_id);

CREATE TABLE IF NOT EXISTS monitoramento.veiculo_quilometragem (
    id         uuid         NOT NULL DEFAULT uuidv7(),
    veiculo_id uuid         NOT NULL,
    data       date,
    km         integer      NOT NULL,
    criado_em  timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT veiculo_quilometragem_pkey PRIMARY KEY (id),
    CONSTRAINT veiculo_quilometragem_veiculo_id_fkey FOREIGN KEY (veiculo_id)
        REFERENCES monitoramento.veiculo (id) ON DELETE CASCADE,
    CONSTRAINT veiculo_quilometragem_nao_negativa CHECK (km >= 0)
);
CREATE INDEX IF NOT EXISTS ix_veiculo_quilometragem_veiculo ON monitoramento.veiculo_quilometragem (veiculo_id, criado_em);

INSERT INTO monitoramento.veiculo_quilometragem (veiculo_id, data, km)
SELECT v.id, NULL, v.quilometragem
FROM monitoramento.veiculo v
WHERE v.quilometragem IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM monitoramento.veiculo_quilometragem q WHERE q.veiculo_id = v.id);

GRANT SELECT, INSERT, UPDATE, DELETE ON monitoramento.veiculo_cuidado TO casa_app;
GRANT SELECT, INSERT, DELETE ON monitoramento.veiculo_quilometragem TO casa_app;
