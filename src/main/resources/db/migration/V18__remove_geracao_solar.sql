BEGIN;
SET LOCAL lock_timeout = '5s';

DROP TABLE IF EXISTS public.geracao;
DROP TABLE IF EXISTS public.geracao_diaria;

COMMIT;
