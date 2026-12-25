SET LOCAL lock_timeout = '5s';

CREATE TABLE IF NOT EXISTS passagens.compra (
    id             bigint GENERATED ALWAYS AS IDENTITY,
    rota_id        bigint,
    rota           varchar(120)  NOT NULL,
    origem         varchar(3)    NOT NULL,
    destino        varchar(3)    NOT NULL,
    ida            date          NOT NULL,
    volta          date,
    companhia      varchar(200),
    valor_pago     numeric(12,2) NOT NULL,
    media_da_epoca integer,
    comprado_por   bigint,
    comprado_em    timestamptz   NOT NULL,
    compromisso_id uuid,
    agenda_origem  varchar(3),
    agenda_destino varchar(3),
    agenda_ida     date,
    agenda_volta   date,
    CONSTRAINT compra_passagem_pkey PRIMARY KEY (id),
    CONSTRAINT compra_passagem_rota_id_fkey FOREIGN KEY (rota_id) REFERENCES passagens.rota (id) ON DELETE SET NULL,
    CONSTRAINT compra_passagem_comprado_por_fkey FOREIGN KEY (comprado_por) REFERENCES public.pessoa (id) ON DELETE SET NULL,
    CONSTRAINT compra_passagem_compromisso_id_fkey FOREIGN KEY (compromisso_id)
        REFERENCES public.compromisso (id) ON DELETE SET NULL DEFERRABLE INITIALLY DEFERRED,
    CONSTRAINT compra_passagem_valor_positivo CHECK (valor_pago > 0),
    CONSTRAINT compra_passagem_volta_depois_da_ida CHECK (volta >= ida)
);
CREATE INDEX IF NOT EXISTS ix_compra_passagem_rota ON passagens.compra (rota_id);
CREATE INDEX IF NOT EXISTS ix_compra_passagem_comprado_por ON passagens.compra (comprado_por);
CREATE INDEX IF NOT EXISTS ix_compra_passagem_compromisso ON passagens.compra (compromisso_id);

GRANT SELECT, INSERT, UPDATE, DELETE ON passagens.compra TO casa_app;
