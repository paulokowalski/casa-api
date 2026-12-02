SET LOCAL lock_timeout = '5s';

ALTER TABLE public.pessoa ADD COLUMN IF NOT EXISTS renda numeric(12,2);

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'pessoa_renda_positiva') THEN
        ALTER TABLE public.pessoa ADD CONSTRAINT pessoa_renda_positiva CHECK (renda > 0);
    END IF;
END
$$;
