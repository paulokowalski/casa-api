SET LOCAL lock_timeout = '5s';

ALTER TABLE crescimento.marco_atingido ALTER COLUMN atingido_em DROP NOT NULL;
