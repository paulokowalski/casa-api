SET LOCAL lock_timeout = '5s';

ALTER TABLE public.compromisso ADD COLUMN IF NOT EXISTS repeticao varchar(10) NOT NULL DEFAULT 'NAO';
ALTER TABLE public.compromisso ADD COLUMN IF NOT EXISTS repetir_ate date;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'compromisso_repeticao_check') THEN
        ALTER TABLE public.compromisso
            ADD CONSTRAINT compromisso_repeticao_check CHECK (repeticao IN ('NAO', 'SEMANAL', 'MENSAL', 'ANUAL'));
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'compromisso_repeticao_sem_periodo') THEN
        ALTER TABLE public.compromisso
            ADD CONSTRAINT compromisso_repeticao_sem_periodo CHECK (repeticao = 'NAO' OR data_fim IS NULL);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'compromisso_repetir_ate_valido') THEN
        ALTER TABLE public.compromisso
            ADD CONSTRAINT compromisso_repetir_ate_valido
            CHECK (repetir_ate IS NULL OR (repeticao <> 'NAO' AND repetir_ate >= data));
    END IF;
END
$$;
