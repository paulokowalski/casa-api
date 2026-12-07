SET LOCAL lock_timeout = '5s';

ALTER TABLE public.compra ADD COLUMN IF NOT EXISTS cadastrada_por_id bigint;
ALTER TABLE public.compra ADD COLUMN IF NOT EXISTS divisao_id uuid;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'compra_cadastrada_por_id_fkey') THEN
        ALTER TABLE public.compra ADD CONSTRAINT compra_cadastrada_por_id_fkey
            FOREIGN KEY (cadastrada_por_id) REFERENCES public.pessoa (id) ON DELETE SET NULL;
    END IF;
END
$$;

CREATE INDEX IF NOT EXISTS compra_cadastrada_por_id_idx ON public.compra (cadastrada_por_id);
CREATE INDEX IF NOT EXISTS compra_divisao_id_idx ON public.compra (divisao_id) WHERE divisao_id IS NOT NULL;
