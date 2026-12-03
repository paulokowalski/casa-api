SET LOCAL lock_timeout = '5s';

CREATE TABLE IF NOT EXISTS public.cartao_fatura_paga (
    cartao_id      uuid NOT NULL,
    competencia    date NOT NULL,
    data_pagamento date NOT NULL,
    CONSTRAINT cartao_fatura_paga_pkey PRIMARY KEY (cartao_id, competencia),
    CONSTRAINT cartao_fatura_paga_cartao_id_fkey FOREIGN KEY (cartao_id) REFERENCES public.tipo_lancamento(id) ON DELETE CASCADE,
    CONSTRAINT cartao_fatura_paga_competencia_dia_1 CHECK (extract(day FROM competencia) = 1)
);

GRANT SELECT, INSERT, UPDATE, DELETE ON public.cartao_fatura_paga TO casa_app;

INSERT INTO public.cartao_fatura_paga (cartao_id, competencia, data_pagamento)
SELECT fatura.cartao_id,
       fatura.competencia,
       least(fatura.competencia + (coalesce(fatura.dia_vencimento, 1) - 1),
             (fatura.competencia + interval '1 month' - interval '1 day')::date)
FROM (
    SELECT DISTINCT c.cartao_id, date_trunc('month', cp.data)::date AS competencia, t.dia_vencimento
    FROM public.compra_parcela cp
    JOIN public.compra c ON c.id = cp.compra_id
    JOIN public.tipo_lancamento t ON t.id = c.cartao_id
    WHERE cp.data < date_trunc('month', current_date)
) fatura
ON CONFLICT (cartao_id, competencia) DO NOTHING;
