SET LOCAL lock_timeout = '5s';

ALTER TABLE public.pessoa ADD COLUMN IF NOT EXISTS tarifa_energia numeric(6,4);

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'pessoa_tarifa_energia_positiva') THEN
        ALTER TABLE public.pessoa
            ADD CONSTRAINT pessoa_tarifa_energia_positiva CHECK (tarifa_energia IS NULL OR tarifa_energia > 0);
    END IF;
END
$$;
