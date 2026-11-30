BEGIN;
SET LOCAL lock_timeout = '5s';

CREATE TABLE IF NOT EXISTS monitoramento.veiculo (
    id              uuid          NOT NULL DEFAULT uuidv7(),
    apelido         varchar(60)   NOT NULL,
    codigo_fipe     varchar(8)    NOT NULL,
    ano_modelo      varchar(10)   NOT NULL,
    marca           varchar(80)   NOT NULL,
    modelo          varchar(150)  NOT NULL,
    ano             smallint      NOT NULL,
    combustivel     varchar(30)   NOT NULL,
    placa           varchar(7),
    cor             varchar(30),
    motor           varchar(60),
    potencia_cv     smallint,
    cambio          varchar(30),
    consumo_cidade  numeric(4,1),
    consumo_estrada numeric(4,1),
    quilometragem   integer,
    observacoes     varchar(500),
    criado_em       timestamptz   NOT NULL DEFAULT now(),
    atualizado_em   timestamptz   NOT NULL DEFAULT now(),
    CONSTRAINT veiculo_pkey PRIMARY KEY (id),
    CONSTRAINT veiculo_codigo_fipe_formato CHECK (codigo_fipe ~ '^[0-9]{6}-[0-9]$'),
    CONSTRAINT veiculo_ano_modelo_formato CHECK (ano_modelo ~ '^[0-9]{4,5}-[0-9]+$'),
    CONSTRAINT veiculo_placa_formato CHECK (placa ~ '^[A-Z]{3}[0-9][A-Z0-9][0-9]{2}$'),
    CONSTRAINT veiculo_potencia_positiva CHECK (potencia_cv > 0),
    CONSTRAINT veiculo_consumo_cidade_positivo CHECK (consumo_cidade > 0),
    CONSTRAINT veiculo_consumo_estrada_positivo CHECK (consumo_estrada > 0),
    CONSTRAINT veiculo_quilometragem_nao_negativa CHECK (quilometragem >= 0)
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_veiculo_codigo_fipe ON monitoramento.veiculo (codigo_fipe);

ALTER TABLE monitoramento.carro ADD COLUMN IF NOT EXISTS ano_modelo varchar(10);
ALTER TABLE monitoramento.carro DROP CONSTRAINT IF EXISTS carro_ano_modelo_formato;
ALTER TABLE monitoramento.carro
    ADD CONSTRAINT carro_ano_modelo_formato CHECK (ano_modelo ~ '^[0-9]{4,5}-[0-9]+$');
CREATE UNIQUE INDEX IF NOT EXISTS ux_carro_codigo_ano_modelo_mes
    ON monitoramento.carro (codigo_veiculo, ano_modelo, mes_referencia) NULLS NOT DISTINCT;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_constraint
               WHERE conrelid = 'monitoramento.carro'::regclass AND conname = 'carro_pkey') THEN
        ALTER TABLE monitoramento.carro DROP CONSTRAINT carro_pkey;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conrelid = 'monitoramento.carro'::regclass AND contype = 'p') THEN
        ALTER TABLE monitoramento.carro ADD CONSTRAINT uq_carro_id PRIMARY KEY USING INDEX uq_carro_id;
    END IF;
END $$;

GRANT SELECT, INSERT, UPDATE, DELETE ON monitoramento.veiculo TO casa_app;
GRANT INSERT ON monitoramento.carro TO casa_app;

COMMIT;
