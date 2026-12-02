SET LOCAL lock_timeout = '5s';

ALTER TABLE public.pessoa ADD COLUMN IF NOT EXISTS orcamento_cartao numeric(12,2);

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'pessoa_orcamento_cartao_positivo') THEN
        ALTER TABLE public.pessoa ADD CONSTRAINT pessoa_orcamento_cartao_positivo CHECK (orcamento_cartao > 0);
    END IF;
END
$$;

CREATE TABLE IF NOT EXISTS public.orcamento_cartao_mensal (
    pessoa_id   bigint        NOT NULL,
    competencia date          NOT NULL,
    valor       numeric(12,2) NOT NULL,
    CONSTRAINT orcamento_cartao_mensal_pkey PRIMARY KEY (pessoa_id, competencia),
    CONSTRAINT orcamento_cartao_mensal_pessoa_id_fkey FOREIGN KEY (pessoa_id) REFERENCES public.pessoa(id) ON DELETE CASCADE,
    CONSTRAINT orcamento_cartao_mensal_competencia_dia_1 CHECK (extract(day FROM competencia) = 1),
    CONSTRAINT orcamento_cartao_mensal_valor_nao_negativo CHECK (valor >= 0)
);

GRANT SELECT, INSERT, UPDATE, DELETE ON public.orcamento_cartao_mensal TO casa_app;
