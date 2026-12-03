SET LOCAL lock_timeout = '5s';

CREATE TABLE IF NOT EXISTS public.google_conta (
    pessoa_id              bigint        NOT NULL,
    refresh_token_cifrado  text          NOT NULL,
    email                  varchar(200),
    calendario_casa_id     varchar(300),
    conectado_em           timestamptz   NOT NULL DEFAULT now(),
    sincronizado_em        timestamptz,
    erro                   varchar(300),
    CONSTRAINT google_conta_pkey PRIMARY KEY (pessoa_id),
    CONSTRAINT google_conta_pessoa_id_fkey FOREIGN KEY (pessoa_id) REFERENCES public.pessoa(id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS public.google_evento (
    pessoa_id      bigint        NOT NULL,
    calendario_id  varchar(300)  NOT NULL,
    evento_id      varchar(300)  NOT NULL,
    calendario     varchar(200),
    titulo         varchar(300)  NOT NULL,
    data           date          NOT NULL,
    hora           time,
    data_fim       date,
    local          varchar(300),
    link           varchar(600),
    feriado        boolean       NOT NULL DEFAULT false,
    CONSTRAINT google_evento_pkey PRIMARY KEY (pessoa_id, calendario_id, evento_id),
    CONSTRAINT google_evento_pessoa_id_fkey FOREIGN KEY (pessoa_id) REFERENCES public.pessoa(id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS ix_google_evento_pessoa_data ON public.google_evento (pessoa_id, data);

CREATE TABLE IF NOT EXISTS public.google_item_enviado (
    pessoa_id  bigint        NOT NULL,
    chave      varchar(200)  NOT NULL,
    evento_id  varchar(300)  NOT NULL,
    data       date          NOT NULL,
    hash       varchar(64)   NOT NULL,
    CONSTRAINT google_item_enviado_pkey PRIMARY KEY (pessoa_id, chave),
    CONSTRAINT google_item_enviado_pessoa_id_fkey FOREIGN KEY (pessoa_id) REFERENCES public.pessoa(id) ON DELETE CASCADE
);

GRANT SELECT, INSERT, UPDATE, DELETE ON public.google_conta, public.google_evento, public.google_item_enviado TO casa_app;
