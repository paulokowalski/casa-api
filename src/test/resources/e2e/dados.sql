INSERT INTO public.pessoa (nome, email, papel) VALUES ('ADMIN E2E', 'admin@e2e.local', 'ADMIN');

INSERT INTO passagens.robo (id, sincronizado_em, intervalo_horas, moeda) VALUES (1, now(), 6, 'BRL');

INSERT INTO public.tipo_lancamento (id, nome) VALUES ('00000000-0000-0000-0000-0000000000c1', 'E2E CARTAO');
INSERT INTO public.pessoa (nome, email) VALUES ('E2E COMPRADOR', 'comprador@e2e.local');
INSERT INTO public.categorias (id, nome) VALUES ('00000000-0000-0000-0000-0000000000a1', 'E2E CATEGORIA');
INSERT INTO public.compra (id, produto, valor, data_compra, numero_parcelas, pessoa_id, cartao_id, categoria_id) VALUES
    ('00000000-0000-0000-0000-0000000000b1', 'TV E2E', 300.00, '2031-01-15', 3, (SELECT id FROM public.pessoa WHERE nome = 'E2E COMPRADOR'),
     '00000000-0000-0000-0000-0000000000c1', '00000000-0000-0000-0000-0000000000a1'),
    ('00000000-0000-0000-0000-0000000000b2', 'MERCADO E2E', 50.00, '2031-01-10', 1, (SELECT id FROM public.pessoa WHERE nome = 'E2E COMPRADOR'),
     '00000000-0000-0000-0000-0000000000c1', '00000000-0000-0000-0000-0000000000a1');
INSERT INTO public.compra_parcela (compra_id, numero, valor, data) VALUES
    ('00000000-0000-0000-0000-0000000000b1', 1, 100.00, '2031-02-15'),
    ('00000000-0000-0000-0000-0000000000b1', 2, 100.00, '2031-03-15'),
    ('00000000-0000-0000-0000-0000000000b1', 3, 100.00, '2031-04-15'),
    ('00000000-0000-0000-0000-0000000000b2', 1, 50.00, '2031-02-10');

INSERT INTO passagens.alerta (chave, rota, origem, destino, ida, volta, preco, criado_em) VALUES
    ('E2E ROTA|FOR|GRU|2099-01-10|', 'E2E ROTA', 'FOR', 'GRU', '2099-01-10', NULL, 900, now());

INSERT INTO precos.robo (id, sincronizado_em, intervalo_horas) VALUES (1, now(), 3);
INSERT INTO precos.produto (nome, termo_busca, deve_conter, preco_alvo) VALUES ('E2E PRODUTO', 'e2e', '{e2e,256gb}', 800);
INSERT INTO precos.preco (produto_id, preco, loja, fonte, titulo, url, consultado_em) VALUES
    ((SELECT id FROM precos.produto WHERE nome = 'E2E PRODUTO'), 900.00, 'LOJA E2E', 'KaBuM!', 'E2E 256GB', 'https://e2e.local/1', now() - interval '1 day'),
    ((SELECT id FROM precos.produto WHERE nome = 'E2E PRODUTO'), 950.50, 'LOJA E2E', 'Buscapé', 'E2E 256GB', 'https://e2e.local/2', now()),
    ((SELECT id FROM precos.produto WHERE nome = 'E2E PRODUTO'), 990.00, 'Eneba (Global)', 'Eneba', 'E2E 256GB', 'https://e2e.local/3', now());
INSERT INTO precos.alerta (produto_id, preco, loja, url, motivos) VALUES
    ((SELECT id FROM precos.produto WHERE nome = 'E2E PRODUTO'), 900.00, 'LOJA E2E', 'https://e2e.local/1', 'teste e2e');
INSERT INTO precos.produto (nome, termo_busca, deve_conter) VALUES
    ('E2E ANUNCIO ERRADO', 'console', '{console}'), ('E2E SUMIDO', 'sumido', '{}');
INSERT INTO precos.preco (produto_id, preco, loja, fonte, titulo, url, consultado_em)
SELECT p.id, v.preco, 'LOJA E2E', v.fonte, v.titulo, v.url, now() - v.dias * interval '1 day' FROM precos.produto p, (VALUES
    (4000.00, 'KaBuM!', 'Console 1TB', 'https://e2e.local/certo', 2),
    (1500.00, 'Buscapé', 'Console 1TB Vitríne', 'https://e2e.local/errado', 2),
    (3752.96, 'Inter Shop', 'Console 1TB · R$ 3.950,48 com 5% de cashback (R$ 197,52 de volta)', 'https://e2e.local/inter', 0),
    (1600.00, 'Buscapé', 'Console 1TB Vitríne', 'https://e2e.local/errado', 0)) AS v (preco, fonte, titulo, url, dias)
WHERE p.nome = 'E2E ANUNCIO ERRADO';
INSERT INTO precos.preco (produto_id, preco, loja, fonte, titulo, url, consultado_em)
SELECT id, 100 + n, 'LOJA E2E', 'KaBuM!', 'Sumido', 'https://e2e.local/sumido', now() - interval '2 days' - n * interval '3 hours'
FROM precos.produto, generate_series(0, 7) AS n WHERE nome = 'E2E SUMIDO';
INSERT INTO precos.preco (produto_id, preco, loja, fonte, titulo, url, consultado_em)
SELECT id, 5000, 'LOJA E2E', 'KaBuM!', 'Sumido', 'https://e2e.local/sumido', now() - interval '31 days'
FROM precos.produto WHERE nome = 'E2E SUMIDO';
INSERT INTO precos.produto (nome, ativo, termo_busca) VALUES ('E2E FAIXAS', false, 'faixas');
INSERT INTO precos.preco (produto_id, preco, loja, fonte, titulo, url, consultado_em)
SELECT p.id, v.preco, 'LOJA E2E', 'KaBuM!', 'Faixas', 'https://e2e.local/faixas',
       (date_trunc('day', now() AT TIME ZONE 'America/Sao_Paulo') - v.dias * interval '1 day' + v.hora) AT TIME ZONE 'America/Sao_Paulo'
FROM precos.produto p, (VALUES
    (100.00, 90, interval '23 hours 59 minutes'),
    (700.00, 89, interval '0'),
    (800.00, 30, interval '23 hours 59 minutes'),
    (1000.00, 29, interval '0'),
    (1200.00, 10, interval '10 hours'),
    (1100.00, 10, interval '22 hours'),
    (900.01, 5, interval '12 hours')) AS v (preco, dias, hora)
WHERE p.nome = 'E2E FAIXAS';
INSERT INTO precos.alerta (produto_id, preco, loja, url, motivos, criado_em)
SELECT produto_id, preco, loja, url, CASE preco WHEN 1500.00 THEN 'alerta errado' ELSE 'alerta certo' END, consultado_em
FROM precos.preco WHERE preco IN (1500.00, 4000.00) AND url IN ('https://e2e.local/errado', 'https://e2e.local/certo');
INSERT INTO precos.estado (produto_id, falhas_seguidas)
SELECT id, 5 FROM precos.produto WHERE nome IN ('E2E ANUNCIO ERRADO', 'E2E SUMIDO');
