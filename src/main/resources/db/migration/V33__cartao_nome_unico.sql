SET lock_timeout = '5min';

DROP INDEX CONCURRENTLY IF EXISTS public.uq_tipo_lancamento_nome;

CREATE UNIQUE INDEX CONCURRENTLY IF NOT EXISTS uq_tipo_lancamento_nome ON public.tipo_lancamento (upper(btrim(nome)));

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_index i JOIN pg_class c ON c.oid = i.indexrelid
               WHERE NOT i.indisvalid AND c.relname = 'uq_tipo_lancamento_nome') THEN
        RAISE EXCEPTION 'O índice uq_tipo_lancamento_nome ficou inválido (há cartões com o mesmo nome). Renomeie ou junte os cartões repetidos e rode o script de novo';
    END IF;
END $$;
