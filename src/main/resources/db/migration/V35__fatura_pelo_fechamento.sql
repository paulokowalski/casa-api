SET LOCAL lock_timeout = '5s';

ALTER TABLE public.tipo_lancamento ADD COLUMN IF NOT EXISTS dia_fechamento integer;
ALTER TABLE public.compra ADD COLUMN IF NOT EXISTS primeira_fatura date;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conname = 'tipo_lancamento_dia_fechamento_valido' AND conrelid = 'public.tipo_lancamento'::regclass) THEN
        ALTER TABLE public.tipo_lancamento ADD CONSTRAINT tipo_lancamento_dia_fechamento_valido CHECK (dia_fechamento BETWEEN 1 AND 31);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conname = 'compra_primeira_fatura_dia_um' AND conrelid = 'public.compra'::regclass) THEN
        ALTER TABLE public.compra ADD CONSTRAINT compra_primeira_fatura_dia_um CHECK (extract(day FROM primeira_fatura) = 1);
    END IF;
END
$$;

UPDATE public.compra c
SET primeira_fatura = date_trunc('month', cp.data)::date
FROM public.compra_parcela cp
WHERE cp.compra_id = c.id AND cp.numero = 1 AND c.primeira_fatura IS NULL;
