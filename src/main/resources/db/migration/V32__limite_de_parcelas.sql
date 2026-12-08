SET LOCAL lock_timeout = '5s';

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conname = 'ck_compra_numero_parcelas_maximo' AND conrelid = 'public.compra'::regclass) THEN
        ALTER TABLE public.compra ADD CONSTRAINT ck_compra_numero_parcelas_maximo CHECK (numero_parcelas <= 120) NOT VALID;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conname = 'ck_conta_total_parcelas_maximo' AND conrelid = 'public.conta'::regclass) THEN
        ALTER TABLE public.conta ADD CONSTRAINT ck_conta_total_parcelas_maximo CHECK (total_parcelas IS NULL OR total_parcelas <= 600) NOT VALID;
    END IF;
END
$$;

ALTER TABLE public.compra VALIDATE CONSTRAINT ck_compra_numero_parcelas_maximo;
ALTER TABLE public.conta VALIDATE CONSTRAINT ck_conta_total_parcelas_maximo;
