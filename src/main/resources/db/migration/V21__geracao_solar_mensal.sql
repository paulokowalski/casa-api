SET LOCAL lock_timeout = '5s';

CREATE TABLE IF NOT EXISTS public.geracao_solar_mensal (
    mes          date          NOT NULL,
    energia_kwh  numeric(9,2)  NOT NULL,
    importado_em timestamptz   NOT NULL DEFAULT now(),
    CONSTRAINT geracao_solar_mensal_pkey PRIMARY KEY (mes),
    CONSTRAINT geracao_solar_mensal_primeiro_dia CHECK (extract(day FROM mes) = 1),
    CONSTRAINT geracao_solar_mensal_energia_positiva CHECK (energia_kwh > 0)
);

GRANT SELECT, INSERT, UPDATE, DELETE ON public.geracao_solar_mensal TO casa_app;
