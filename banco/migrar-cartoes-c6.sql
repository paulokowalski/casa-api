-- Junta no cartão "C6" todos os cartões que têm "c6" no nome (sem diferenciar maiúsculas).
--
-- 1. Cria o cartão "C6" (ou usa o que já existir com esse nome exato).
-- 2. Passa as compras dos outros cartões com "c6" no nome para ele.
-- 3. Apaga os cartões antigos, que ficaram sem compras.
--
-- O dia de vencimento do novo cartão vem dos antigos quando todos têm o mesmo dia;
-- se forem diferentes, fica vazio e você ajusta na tela de cartões.
-- As faturas antigas do Google Agenda somem na próxima sincronização.
--
-- Rode tudo de uma vez (é uma transação só; se der erro, nada muda):
--   psql ... -v ON_ERROR_STOP=1 -f migrar-cartoes-c6.sql
--
-- Para só ver o que mudaria, troque o COMMIT do final por ROLLBACK.

BEGIN;
SET LOCAL lock_timeout = '5s';

-- O que vai mudar
SELECT t.nome AS cartao_antigo, t.dia_vencimento, count(c.id) AS compras
FROM public.tipo_lancamento t
LEFT JOIN public.compra c ON c.cartao_id = t.id
WHERE t.nome ILIKE '%c6%' AND upper(trim(t.nome)) <> 'C6'
GROUP BY t.id, t.nome, t.dia_vencimento
ORDER BY t.nome;

DO $$
DECLARE
    novo        uuid;
    dia         integer;
    antigos     uuid[];
    movidas     integer;
    apagados    integer;
BEGIN
    SELECT array_agg(id) INTO antigos
    FROM public.tipo_lancamento
    WHERE nome ILIKE '%c6%' AND upper(trim(nome)) <> 'C6';

    IF antigos IS NULL THEN
        RAISE NOTICE 'Nenhum cartão com "c6" no nome para migrar';
        RETURN;
    END IF;

    -- Trava os cartões envolvidos para ninguém lançar compra neles no meio da migração
    PERFORM 1 FROM public.tipo_lancamento WHERE id = ANY (antigos) FOR UPDATE;

    SELECT id INTO novo FROM public.tipo_lancamento WHERE upper(trim(nome)) = 'C6';

    IF novo IS NULL THEN
        SELECT CASE WHEN count(DISTINCT dia_vencimento) = 1 THEN min(dia_vencimento) END INTO dia
        FROM public.tipo_lancamento WHERE id = ANY (antigos);

        INSERT INTO public.tipo_lancamento (nome, dia_vencimento)
        VALUES ('C6', dia)
        RETURNING id INTO novo;
        RAISE NOTICE 'Cartão C6 criado (vencimento: %)', coalesce(dia::text, 'vazio');
    ELSE
        RAISE NOTICE 'Cartão C6 já existia; as compras vão para ele';
    END IF;

    UPDATE public.compra SET cartao_id = novo WHERE cartao_id = ANY (antigos);
    GET DIAGNOSTICS movidas = ROW_COUNT;

    DELETE FROM public.tipo_lancamento WHERE id = ANY (antigos);
    GET DIAGNOSTICS apagados = ROW_COUNT;

    RAISE NOTICE '% compras movidas para o C6; % cartões antigos apagados', movidas, apagados;
END $$;

-- Como ficou
SELECT t.nome, t.dia_vencimento, count(c.id) AS compras
FROM public.tipo_lancamento t
LEFT JOIN public.compra c ON c.cartao_id = t.id
WHERE t.nome ILIKE '%c6%'
GROUP BY t.id, t.nome, t.dia_vencimento;

COMMIT;
