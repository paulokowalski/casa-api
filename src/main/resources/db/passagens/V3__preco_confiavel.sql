SET LOCAL lock_timeout = '5s';

ALTER TABLE passagens.rota ADD COLUMN IF NOT EXISTS precos_desde timestamptz;
