SET LOCAL lock_timeout = '5s';

INSERT INTO public.cartao_fatura_paga (cartao_id, competencia, data_pagamento)
SELECT c.cartao_id, fp.competencia, min(fp.data_pagamento)
FROM public.fatura_paga fp
JOIN public.compra c ON c.pessoa_id = fp.pessoa_id
JOIN public.compra_parcela cp ON cp.compra_id = c.id
    AND cp.data >= fp.competencia AND cp.data < fp.competencia + interval '1 month'
GROUP BY c.cartao_id, fp.competencia
ON CONFLICT (cartao_id, competencia) DO NOTHING;
