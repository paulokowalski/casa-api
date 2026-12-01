SET LOCAL lock_timeout = '5s';

CREATE SCHEMA IF NOT EXISTS precos;

CREATE TABLE IF NOT EXISTS precos.produto (
    id            bigint GENERATED ALWAYS AS IDENTITY,
    nome          varchar(80)   NOT NULL,
    ativo         boolean       NOT NULL DEFAULT true,
    termo_busca   varchar(120)  NOT NULL,
    deve_conter   text[]        NOT NULL DEFAULT '{}',
    nao_conter    text[]        NOT NULL DEFAULT '{}',
    preco_alvo    numeric(12,2),
    preco_minimo  numeric(12,2),
    queda_pct     smallint      NOT NULL DEFAULT 10,
    criado_em     timestamptz   NOT NULL DEFAULT now(),
    atualizado_em timestamptz   NOT NULL DEFAULT now(),
    CONSTRAINT produto_pkey PRIMARY KEY (id),
    CONSTRAINT produto_preco_alvo_positivo CHECK (preco_alvo > 0),
    CONSTRAINT produto_preco_minimo_positivo CHECK (preco_minimo > 0),
    CONSTRAINT produto_queda_pct_faixa CHECK (queda_pct BETWEEN 1 AND 90)
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_produto_nome ON precos.produto (lower(nome));

CREATE TABLE IF NOT EXISTS precos.preco (
    id            bigint GENERATED ALWAYS AS IDENTITY,
    produto_id    bigint        NOT NULL,
    preco         numeric(12,2) NOT NULL,
    loja          varchar(120),
    fonte         varchar(30)   NOT NULL,
    titulo        varchar(300),
    url           text,
    consultado_em timestamptz   NOT NULL DEFAULT now(),
    CONSTRAINT preco_pkey PRIMARY KEY (id),
    CONSTRAINT preco_produto_id_fkey FOREIGN KEY (produto_id) REFERENCES precos.produto (id) ON DELETE CASCADE,
    CONSTRAINT preco_preco_positivo CHECK (preco > 0)
);
CREATE INDEX IF NOT EXISTS ix_preco_produto_em ON precos.preco (produto_id, consultado_em);

CREATE TABLE IF NOT EXISTS precos.alerta (
    id         bigint GENERATED ALWAYS AS IDENTITY,
    produto_id bigint        NOT NULL,
    preco      numeric(12,2) NOT NULL,
    loja       varchar(120),
    url        text,
    motivos    varchar(500)  NOT NULL,
    criado_em  timestamptz   NOT NULL DEFAULT now(),
    CONSTRAINT alerta_pkey PRIMARY KEY (id),
    CONSTRAINT alerta_produto_id_fkey FOREIGN KEY (produto_id) REFERENCES precos.produto (id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS ix_alerta_produto_em ON precos.alerta (produto_id, criado_em);

CREATE TABLE IF NOT EXISTS precos.estado (
    produto_id          bigint        NOT NULL,
    ultimo_alerta_preco numeric(12,2),
    falhas_seguidas     integer       NOT NULL DEFAULT 0,
    falha_avisada       boolean       NOT NULL DEFAULT false,
    CONSTRAINT estado_pkey PRIMARY KEY (produto_id),
    CONSTRAINT estado_produto_id_fkey FOREIGN KEY (produto_id) REFERENCES precos.produto (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS precos.robo (
    id              smallint     NOT NULL,
    sincronizado_em timestamptz  NOT NULL,
    intervalo_horas numeric(5,2) NOT NULL,
    CONSTRAINT robo_pkey PRIMARY KEY (id),
    CONSTRAINT robo_id_unico CHECK (id = 1)
);

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'robo_precos') THEN
        CREATE ROLE robo_precos LOGIN;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'casa_app') THEN
        CREATE ROLE casa_app LOGIN;
    END IF;
    EXECUTE format('GRANT CONNECT ON DATABASE %I TO robo_precos', current_database());
END $$;

ALTER ROLE robo_precos SET statement_timeout = '30s';
ALTER ROLE robo_precos SET idle_in_transaction_session_timeout = '60s';

GRANT USAGE ON SCHEMA precos TO robo_precos, casa_app;
GRANT SELECT ON precos.produto TO robo_precos;
GRANT SELECT, INSERT ON precos.preco, precos.alerta TO robo_precos;
GRANT SELECT, INSERT, UPDATE, DELETE ON precos.estado, precos.robo TO robo_precos;

GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA precos TO casa_app;
ALTER DEFAULT PRIVILEGES FOR ROLE postgres IN SCHEMA precos
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO casa_app;

