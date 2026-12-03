SET LOCAL lock_timeout = '5s';

INSERT INTO public.categorias (nome, descricao)
SELECT 'Outros', 'Compras sem categoria'
WHERE NOT EXISTS (SELECT 1 FROM public.categorias WHERE upper(trim(nome)) = 'OUTROS');

UPDATE public.compra
SET categoria_id = (SELECT id FROM public.categorias WHERE upper(trim(nome)) = 'OUTROS' ORDER BY id LIMIT 1)
WHERE categoria_id IS NULL;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conname = 'compra_categoria_id_not_null' AND conrelid = 'public.compra'::regclass) THEN
        ALTER TABLE public.compra ADD CONSTRAINT compra_categoria_id_not_null NOT NULL categoria_id NOT VALID;
    END IF;
END
$$;

ALTER TABLE public.compra VALIDATE CONSTRAINT compra_categoria_id_not_null;
