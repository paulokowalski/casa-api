SET LOCAL lock_timeout = '5s';

ALTER TABLE public.pessoa ADD COLUMN IF NOT EXISTS versao_sessao integer NOT NULL DEFAULT 0;
