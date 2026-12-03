SET LOCAL lock_timeout = '5s';

ALTER TABLE public.compromisso ADD COLUMN IF NOT EXISTS data_fim date;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'compromisso_data_fim_depois_do_inicio') THEN
        ALTER TABLE public.compromisso ADD CONSTRAINT compromisso_data_fim_depois_do_inicio CHECK (data_fim > data);
    END IF;
END
$$;
