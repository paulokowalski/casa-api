SET LOCAL lock_timeout = '5s';

ALTER TABLE public.pessoa ADD COLUMN IF NOT EXISTS telegram_chat_id varchar(32);
ALTER TABLE public.tipo_lancamento ADD COLUMN IF NOT EXISTS dia_vencimento integer;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'tipo_lancamento_dia_vencimento_valido') THEN
        ALTER TABLE public.tipo_lancamento ADD CONSTRAINT tipo_lancamento_dia_vencimento_valido CHECK (dia_vencimento BETWEEN 1 AND 31);
    END IF;
END
$$;

CREATE TABLE IF NOT EXISTS public.compromisso (
    id            uuid          NOT NULL,
    pessoa_id     bigint        NOT NULL,
    titulo        varchar(100)  NOT NULL,
    data          date          NOT NULL,
    hora          time,
    local         varchar(120),
    observacao    varchar(1000),
    alerta        varchar(15)   NOT NULL DEFAULT 'NO_DIA',
    concluido     boolean       NOT NULL DEFAULT false,
    criado_em     timestamptz   NOT NULL DEFAULT now(),
    atualizado_em timestamptz   NOT NULL DEFAULT now(),
    CONSTRAINT compromisso_pkey PRIMARY KEY (id),
    CONSTRAINT compromisso_pessoa_id_fkey FOREIGN KEY (pessoa_id) REFERENCES public.pessoa(id) ON DELETE CASCADE,
    CONSTRAINT compromisso_alerta_check CHECK (alerta IN ('NENHUM', 'NA_HORA', 'UMA_HORA_ANTES', 'NO_DIA', 'NA_VESPERA'))
);
CREATE INDEX IF NOT EXISTS ix_compromisso_pessoa_data ON public.compromisso (pessoa_id, data);

CREATE TABLE IF NOT EXISTS public.agenda_alerta_enviado (
    pessoa_id  bigint        NOT NULL,
    chave      varchar(200)  NOT NULL,
    enviado_em timestamptz   NOT NULL DEFAULT now(),
    CONSTRAINT agenda_alerta_enviado_pkey PRIMARY KEY (pessoa_id, chave),
    CONSTRAINT agenda_alerta_enviado_pessoa_id_fkey FOREIGN KEY (pessoa_id) REFERENCES public.pessoa(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS ix_agenda_alerta_enviado_em ON public.agenda_alerta_enviado (enviado_em);

GRANT SELECT, INSERT, UPDATE, DELETE ON public.compromisso, public.agenda_alerta_enviado TO casa_app;
