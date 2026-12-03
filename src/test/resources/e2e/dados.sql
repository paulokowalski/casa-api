INSERT INTO public.pessoa (nome, email) VALUES ('ADMIN E2E', 'admin@e2e.local');

INSERT INTO passagens.robo (id, sincronizado_em, intervalo_horas, moeda) VALUES (1, now(), 6, 'BRL');

INSERT INTO monitoramento.carro (codigo_veiculo, mes_referencia, combustivel, marca, modelo, ano, valor) VALUES
    ('E2E-001', '12/2025', 'Gasolina', 'MARCA E2E', 'MODELO E2E', '2020', 51000.50),
    ('E2E-001', '01/2026', 'Gasolina', 'MARCA E2E', 'MODELO E2E', '2020', 50500.00),
    ('E2E-001', '11/2025', 'Gasolina', 'MARCA E2E', 'MODELO E2E', '2020', 52000.00);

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
