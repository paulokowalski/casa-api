SET LOCAL lock_timeout = '5s';

CREATE TABLE IF NOT EXISTS public.compromisso_data_pulada (
    compromisso_id uuid NOT NULL,
    data           date NOT NULL,
    CONSTRAINT compromisso_data_pulada_pkey PRIMARY KEY (compromisso_id, data),
    CONSTRAINT compromisso_data_pulada_compromisso_id_fkey FOREIGN KEY (compromisso_id)
        REFERENCES public.compromisso (id) ON DELETE CASCADE
);

GRANT SELECT, INSERT, DELETE ON public.compromisso_data_pulada TO casa_app;
