SET LOCAL lock_timeout = '5s';

ALTER TABLE crescimento.registro ADD COLUMN IF NOT EXISTS retorno_realizado boolean NOT NULL DEFAULT false;
