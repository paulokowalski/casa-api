SET LOCAL lock_timeout = '5s';

ALTER TABLE public.conta ADD COLUMN IF NOT EXISTS parcelas_antecipadas integer NOT NULL DEFAULT 0;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conrelid = 'public.conta'::regclass AND conname = 'ck_conta_parcelas_antecipadas') THEN
        ALTER TABLE public.conta ADD CONSTRAINT ck_conta_parcelas_antecipadas
            CHECK (parcelas_antecipadas >= 0 AND (parcelas_antecipadas = 0 OR tipo = 'PARCELADA'));
    END IF;
END $$;

