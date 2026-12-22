SET LOCAL lock_timeout = '5s';

ALTER TABLE public.categorias ADD COLUMN IF NOT EXISTS grupo_orcamento text;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conname = 'categorias_grupo_orcamento_valido' AND conrelid = 'public.categorias'::regclass) THEN
        ALTER TABLE public.categorias ADD CONSTRAINT categorias_grupo_orcamento_valido
            CHECK (grupo_orcamento IN ('ESSENCIAL', 'ESTILO_DE_VIDA'));
    END IF;
END
$$;
