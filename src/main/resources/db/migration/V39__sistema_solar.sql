SET LOCAL lock_timeout = '5s';

CREATE TABLE IF NOT EXISTS public.sistema_solar (
    id           smallint      NOT NULL,
    custo        numeric(12,2),
    instalado_em date,
    CONSTRAINT sistema_solar_pkey PRIMARY KEY (id),
    CONSTRAINT sistema_solar_linha_unica CHECK (id = 1),
    CONSTRAINT sistema_solar_custo_positivo CHECK (custo > 0)
);

GRANT SELECT, INSERT, UPDATE, DELETE ON public.sistema_solar TO casa_app;
