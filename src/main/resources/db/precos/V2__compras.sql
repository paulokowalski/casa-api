SET LOCAL lock_timeout = '5s';

CREATE TABLE IF NOT EXISTS precos.compra (
    id             bigint GENERATED ALWAYS AS IDENTITY,
    produto_id     bigint,
    produto        varchar(80)   NOT NULL,
    loja           varchar(120),
    valor_pago     numeric(12,2) NOT NULL,
    media_da_epoca numeric(12,2),
    comprado_por   bigint,
    comprado_em    date          NOT NULL,
    vigiar_ate     date,
    CONSTRAINT compra_produto_pkey PRIMARY KEY (id),
    CONSTRAINT compra_produto_produto_id_fkey FOREIGN KEY (produto_id) REFERENCES precos.produto (id) ON DELETE SET NULL,
    CONSTRAINT compra_produto_comprado_por_fkey FOREIGN KEY (comprado_por) REFERENCES public.pessoa (id) ON DELETE SET NULL,
    CONSTRAINT compra_produto_valor_positivo CHECK (valor_pago > 0)
);
CREATE INDEX IF NOT EXISTS ix_compra_produto_produto ON precos.compra (produto_id);
CREATE INDEX IF NOT EXISTS ix_compra_produto_comprado_por ON precos.compra (comprado_por);
CREATE UNIQUE INDEX IF NOT EXISTS ux_compra_produto_vigia ON precos.compra (produto_id) WHERE vigiar_ate IS NOT NULL;

GRANT SELECT, INSERT, UPDATE, DELETE ON precos.compra TO casa_app;
