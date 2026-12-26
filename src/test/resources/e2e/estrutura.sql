SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET transaction_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;

CREATE SCHEMA crescimento;

CREATE SCHEMA financa;

CREATE SCHEMA investimento;

CREATE SCHEMA monitoramento;

CREATE SCHEMA passagens;


SET default_tablespace = '';

SET default_table_access_method = heap;

CREATE TABLE crescimento.crianca (
    id uuid NOT NULL,
    familia_id uuid NOT NULL,
    nome character varying(60) NOT NULL,
    nascimento date NOT NULL,
    sexo character(1) NOT NULL,
    idade_gestacional_semanas numeric(3,1),
    peso_nascer_kg numeric(5,3),
    comprimento_nascer_cm numeric(4,1),
    perimetro_nascer_cm numeric(4,1),
    foto_id uuid,
    criado_em timestamp with time zone DEFAULT now() NOT NULL,
    atualizado_em timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT crianca_idade_gestacional_semanas_check CHECK (((idade_gestacional_semanas >= (22)::numeric) AND (idade_gestacional_semanas <= (44)::numeric))),
    CONSTRAINT crianca_sexo_check CHECK ((sexo = ANY (ARRAY['M'::bpchar, 'F'::bpchar])))
);

CREATE TABLE crescimento.familia (
    id uuid NOT NULL,
    nome character varying(80) NOT NULL,
    criado_em timestamp with time zone DEFAULT now() NOT NULL
);

CREATE TABLE crescimento.familia_membro (
    id uuid NOT NULL,
    familia_id uuid NOT NULL,
    usuario_id bigint NOT NULL,
    papel character varying(12) NOT NULL,
    criado_em timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT familia_membro_papel_check CHECK (((papel)::text = ANY ((ARRAY['RESPONSAVEL'::character varying, 'LEITOR'::character varying])::text[])))
);

CREATE TABLE crescimento.foto (
    id uuid NOT NULL,
    familia_id uuid NOT NULL,
    crianca_id uuid NOT NULL,
    chave character varying(200) NOT NULL,
    largura integer NOT NULL,
    altura integer NOT NULL,
    bytes bigint NOT NULL,
    sha256 character(64) NOT NULL,
    tirada_em timestamp without time zone,
    enviada_por bigint,
    criada_em timestamp with time zone DEFAULT now() NOT NULL,
    registro_id uuid,
    ordem smallint
);

CREATE TABLE crescimento.marco_atingido (
    id uuid NOT NULL,
    crianca_id uuid NOT NULL,
    marco_id character varying(20) NOT NULL,
    atingido_em date,
    nota character varying(500),
    marcado_por bigint,
    criado_em timestamp with time zone DEFAULT now() NOT NULL,
    atualizado_em timestamp with time zone DEFAULT now() NOT NULL
);

CREATE TABLE crescimento.medicao (
    id uuid NOT NULL,
    crianca_id uuid NOT NULL,
    data date NOT NULL,
    peso_kg numeric(6,3),
    comprimento_cm numeric(5,1),
    perimetro_cm numeric(4,1),
    observacao character varying(1000),
    criado_por bigint,
    criado_em timestamp with time zone DEFAULT now() NOT NULL,
    atualizado_em timestamp with time zone DEFAULT now() NOT NULL,
    CONSTRAINT ck_medicao_alguma_medida CHECK (((peso_kg IS NOT NULL) OR (comprimento_cm IS NOT NULL) OR (perimetro_cm IS NOT NULL)))
);

CREATE TABLE crescimento.registro (
    id uuid NOT NULL,
    crianca_id uuid NOT NULL,
    data date NOT NULL,
    tipo character varying(10) NOT NULL,
    texto character varying(3000),
    profissional character varying(80),
    proxima_consulta date,
    album_chave character varying(40),
    album_titulo character varying(50),
    medicao_id uuid,
    criado_por bigint,
    criado_em timestamp with time zone DEFAULT now() NOT NULL,
    atualizado_em timestamp with time zone DEFAULT now() NOT NULL,
    retorno_realizado boolean DEFAULT false NOT NULL,
    CONSTRAINT registro_tipo_check CHECK (((tipo)::text = ANY ((ARRAY['PESAGEM'::character varying, 'MOMENTO'::character varying, 'CONSULTA'::character varying])::text[])))
);

CREATE TABLE crescimento.vacina_aplicada (
    id uuid NOT NULL,
    crianca_id uuid NOT NULL,
    vacina_id character varying(40) NOT NULL,
    nome character varying(80),
    aplicada_em date NOT NULL,
    lote character varying(40),
    local character varying(80),
    registrado_por bigint,
    criado_em timestamp with time zone DEFAULT now() NOT NULL,
    atualizado_em timestamp with time zone DEFAULT now() NOT NULL
);

CREATE TABLE financa.banco (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    nome text NOT NULL
);

CREATE TABLE financa.cartao (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    banco_id uuid NOT NULL,
    nome text NOT NULL
);

CREATE TABLE investimento.tb_carteira (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    nome character varying NOT NULL
);

CREATE TABLE investimento.tb_investimento_renda_fixa (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    carteira_id uuid NOT NULL,
    tipo_ativo character varying NOT NULL,
    emissor character varying NOT NULL,
    tipo_titulo character varying NOT NULL,
    forma character varying NOT NULL,
    indexidador character varying NOT NULL,
    data_compra date NOT NULL,
    data_vencimento date NOT NULL,
    taxa numeric NOT NULL,
    valor_compra numeric NOT NULL,
    valor_evolucao numeric NOT NULL
);

CREATE TABLE monitoramento.carro (
    codigo_veiculo character varying NOT NULL,
    ano_modelo character varying(10),
    mes_referencia character varying NOT NULL,
    combustivel character varying NOT NULL,
    marca character varying NOT NULL,
    modelo character varying NOT NULL,
    ano character varying NOT NULL,
    valor numeric NOT NULL,
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    mes date GENERATED ALWAYS AS (
        CASE WHEN mes_referencia ~ '^(0[1-9]|1[0-2])/[0-9]{4}$'
             THEN make_date(substr(mes_referencia, 4, 4)::int, substr(mes_referencia, 1, 2)::int, 1)
        END) STORED
);

CREATE TABLE passagens.alerta (
    chave character varying(300) NOT NULL,
    rota character varying(120) NOT NULL,
    origem character varying(4) NOT NULL,
    destino character varying(4) NOT NULL,
    ida date NOT NULL,
    volta date,
    preco integer NOT NULL,
    em timestamp with time zone NOT NULL
);

CREATE TABLE passagens.preco (
    id bigint NOT NULL,
    origem_id bigint NOT NULL,
    rota character varying(120) NOT NULL,
    origem character varying(4) NOT NULL,
    destino character varying(4) NOT NULL,
    ida date NOT NULL,
    volta date,
    preco integer NOT NULL,
    cias character varying(200),
    escalas smallint,
    url text,
    consultado_em timestamp with time zone NOT NULL,
    CONSTRAINT preco_preco_check CHECK ((preco > 0))
);

CREATE SEQUENCE passagens.preco_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER SEQUENCE passagens.preco_id_seq OWNED BY passagens.preco.id;

CREATE TABLE passagens.robo (
    id smallint NOT NULL,
    sincronizado_em timestamp with time zone NOT NULL,
    intervalo_horas numeric(5,2) NOT NULL,
    moeda character varying(3) DEFAULT 'BRL'::character varying NOT NULL,
    CONSTRAINT robo_id_check CHECK ((id = 1))
);

CREATE TABLE passagens.rota (
    nome character varying(120) NOT NULL,
    ordem smallint NOT NULL,
    ativa boolean NOT NULL,
    config jsonb NOT NULL,
    atualizado_em timestamp with time zone DEFAULT now() NOT NULL,
    id bigint NOT NULL,
    criado_em timestamp with time zone DEFAULT now() NOT NULL,
    precos_desde timestamp with time zone
);

CREATE SEQUENCE passagens.rota_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER SEQUENCE passagens.rota_id_seq OWNED BY passagens.rota.id;

CREATE TABLE public.categorias (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    nome character varying(100) NOT NULL,
    descricao text,
    cor character varying(7),
    icone character varying(50),
    ativo boolean DEFAULT true,
    created_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP,
    updated_at timestamp without time zone DEFAULT CURRENT_TIMESTAMP,
    grupo_orcamento text
        CONSTRAINT categorias_grupo_orcamento_valido CHECK (grupo_orcamento IN ('ESSENCIAL', 'ESTILO_DE_VIDA'))
);

COMMENT ON TABLE public.categorias IS 'Tabela de categorias para classificação de compras';

COMMENT ON COLUMN public.categorias.id IS 'Identificador único da categoria';

COMMENT ON COLUMN public.categorias.nome IS 'Nome da categoria';

COMMENT ON COLUMN public.categorias.descricao IS 'Descrição detalhada da categoria';

COMMENT ON COLUMN public.categorias.cor IS 'Código hexadecimal da cor para exibição';

COMMENT ON COLUMN public.categorias.icone IS 'Nome do ícone Material-UI';

COMMENT ON COLUMN public.categorias.ativo IS 'Indica se a categoria está ativa';

CREATE TABLE public.compra (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    nm_produto character varying NOT NULL,
    vl_produto numeric(15,2) NOT NULL,
    dt_compra date NOT NULL,
    nr_parcelas integer NOT NULL,
    dt_cadastrato timestamp without time zone DEFAULT now() NOT NULL,
    cartao_id uuid,
    categoria_id uuid,
    pessoa_id bigint,
    cadastrada_por_id bigint,
    divisao_id uuid,
    primeira_fatura date,
    CONSTRAINT compra_primeira_fatura_dia_um CHECK ((EXTRACT(day FROM primeira_fatura) = (1)::numeric))
);

COMMENT ON COLUMN public.compra.categoria_id IS 'Referência para a categoria da compra';

CREATE TABLE public.compra_parcela (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    compra_id uuid NOT NULL,
    nr_parcela integer NOT NULL,
    vl_parcela numeric(15,2) NOT NULL,
    dt_parcela date NOT NULL
);

CREATE TABLE public.conta (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    pessoa_id bigint NOT NULL,
    categoria_id uuid,
    descricao character varying(120) NOT NULL,
    tipo character varying(10) NOT NULL,
    valor numeric(12,2) NOT NULL,
    dia_vencimento integer NOT NULL,
    competencia_inicio date NOT NULL,
    competencia_fim date,
    parcela_inicial integer,
    total_parcelas integer,
    juros_mes numeric(7,4),
    parcelas_antecipadas integer DEFAULT 0 NOT NULL,
    valor_variavel boolean DEFAULT false NOT NULL,
    debito_automatico boolean DEFAULT false NOT NULL,
    dt_cadastro timestamp without time zone DEFAULT now() NOT NULL,
    CONSTRAINT ck_conta_parcelas CHECK (((((tipo)::text = 'PARCELADA'::text) = (total_parcelas IS NOT NULL)) AND ((parcela_inicial IS NULL) OR ((parcela_inicial >= 1) AND (parcela_inicial <= total_parcelas))))),
    CONSTRAINT ck_conta_parcelas_antecipadas CHECK (((parcelas_antecipadas >= 0) AND ((parcelas_antecipadas = 0) OR ((tipo)::text = 'PARCELADA'::text)))),
    CONSTRAINT ck_conta_periodo CHECK (((competencia_fim IS NULL) OR (competencia_fim >= competencia_inicio))),
    CONSTRAINT conta_dia_vencimento_check CHECK (((dia_vencimento >= 1) AND (dia_vencimento <= 31))),
    CONSTRAINT conta_tipo_check CHECK (((tipo)::text = ANY ((ARRAY['RECORRENTE'::character varying, 'PARCELADA'::character varying, 'UNICA'::character varying])::text[]))),
    CONSTRAINT conta_valor_check CHECK ((valor > (0)::numeric))
);

CREATE TABLE public.conta_lancamento (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    conta_id uuid NOT NULL,
    competencia date NOT NULL,
    numero_parcela integer,
    vencimento date NOT NULL,
    valor numeric(12,2) NOT NULL,
    valor_estimado boolean DEFAULT false NOT NULL,
    paga boolean DEFAULT false NOT NULL,
    data_pagamento date,
    baixa_manual boolean DEFAULT false NOT NULL
);

CREATE TABLE public.fatura_paga (
    pessoa_id bigint NOT NULL,
    competencia date NOT NULL,
    data_pagamento date NOT NULL
);

CREATE TABLE public.geracao_mensal (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    mes character varying NOT NULL,
    geracao numeric NOT NULL
);

CREATE TABLE public.lista_compra (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    item text NOT NULL
);

CREATE TABLE public.pessoa (
    id bigint NOT NULL,
    nome character varying(100) NOT NULL,
    email character varying(100) NOT NULL,
    senha_hash character varying(100),
    papel character varying(10) DEFAULT 'USUARIO'::character varying NOT NULL,
    ativo boolean DEFAULT true NOT NULL,
    renda numeric(12,2),
    orcamento_cartao numeric(12,2),
    telegram_chat_id character varying(32),
    tarifa_energia numeric(6,4),
    versao_sessao integer DEFAULT 0 NOT NULL,
    CONSTRAINT pessoa_tarifa_energia_positiva CHECK ((tarifa_energia > (0)::numeric)),
    CONSTRAINT pessoa_orcamento_cartao_positivo CHECK ((orcamento_cartao > (0)::numeric)),
    CONSTRAINT pessoa_renda_positiva CHECK ((renda > (0)::numeric)),
    CONSTRAINT pessoa_papel_check CHECK (((papel)::text = ANY ((ARRAY['ADMIN'::character varying, 'USUARIO'::character varying])::text[])))
);

CREATE SEQUENCE public.pessoa_id_seq
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER SEQUENCE public.pessoa_id_seq OWNED BY public.pessoa.id;

CREATE TABLE public.rastreamento (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    nome character varying NOT NULL,
    codigo character varying NOT NULL,
    status character varying NOT NULL,
    dt_cadastro timestamp without time zone DEFAULT now() NOT NULL,
    finalizado boolean DEFAULT false
);

CREATE TABLE public.rastreamento_detalhe (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    rastreamento_id uuid NOT NULL,
    status character varying NOT NULL,
    dt_cadastro timestamp without time zone DEFAULT now() NOT NULL
);

CREATE TABLE public.orcamento_cartao_mensal (
    pessoa_id bigint NOT NULL,
    competencia date NOT NULL,
    valor numeric(12,2) NOT NULL,
    CONSTRAINT orcamento_cartao_mensal_competencia_dia_1 CHECK ((EXTRACT(day FROM competencia) = (1)::numeric)),
    CONSTRAINT orcamento_cartao_mensal_valor_nao_negativo CHECK ((valor >= (0)::numeric))
);

CREATE TABLE public.renda_mensal (
    pessoa_id bigint NOT NULL,
    competencia date NOT NULL,
    valor numeric(12,2) NOT NULL,
    CONSTRAINT renda_mensal_valor_check CHECK ((valor >= (0)::numeric))
);

CREATE TABLE public.tipo_lancamento (
    id uuid DEFAULT gen_random_uuid() NOT NULL,
    nome text NOT NULL,
    dia_vencimento integer,
    dia_fechamento integer,
    CONSTRAINT tipo_lancamento_dia_fechamento_valido CHECK (((dia_fechamento >= 1) AND (dia_fechamento <= 31))),
    CONSTRAINT tipo_lancamento_dia_vencimento_valido CHECK (((dia_vencimento >= 1) AND (dia_vencimento <= 31)))
);

CREATE TABLE public.transacao (
    id integer NOT NULL,
    tipo character varying(10) NOT NULL,
    descricao character varying(255) NOT NULL,
    valor numeric(12,2) NOT NULL,
    data date NOT NULL,
    fixa boolean NOT NULL,
    pessoa_id integer NOT NULL,
    ano integer NOT NULL,
    mes integer NOT NULL,
    id_serie character varying(100),
    paga boolean DEFAULT false
);

CREATE SEQUENCE public.transacao_id_seq
    AS integer
    START WITH 1
    INCREMENT BY 1
    NO MINVALUE
    NO MAXVALUE
    CACHE 1;

ALTER SEQUENCE public.transacao_id_seq OWNED BY public.transacao.id;

ALTER TABLE ONLY passagens.preco ALTER COLUMN id SET DEFAULT nextval('passagens.preco_id_seq'::regclass);

ALTER TABLE ONLY passagens.rota ALTER COLUMN id SET DEFAULT nextval('passagens.rota_id_seq'::regclass);

ALTER TABLE ONLY public.pessoa ALTER COLUMN id SET DEFAULT nextval('public.pessoa_id_seq'::regclass);

ALTER TABLE ONLY public.transacao ALTER COLUMN id SET DEFAULT nextval('public.transacao_id_seq'::regclass);

ALTER TABLE ONLY crescimento.crianca
    ADD CONSTRAINT crianca_pkey PRIMARY KEY (id);

ALTER TABLE ONLY crescimento.familia_membro
    ADD CONSTRAINT familia_membro_pkey PRIMARY KEY (id);

ALTER TABLE ONLY crescimento.familia
    ADD CONSTRAINT familia_pkey PRIMARY KEY (id);

ALTER TABLE ONLY crescimento.foto
    ADD CONSTRAINT foto_chave_key UNIQUE (chave);

ALTER TABLE ONLY crescimento.foto
    ADD CONSTRAINT foto_pkey PRIMARY KEY (id);

ALTER TABLE ONLY crescimento.marco_atingido
    ADD CONSTRAINT marco_atingido_pkey PRIMARY KEY (id);

ALTER TABLE ONLY crescimento.medicao
    ADD CONSTRAINT medicao_pkey PRIMARY KEY (id);

ALTER TABLE ONLY crescimento.registro
    ADD CONSTRAINT registro_pkey PRIMARY KEY (id);

ALTER TABLE ONLY crescimento.familia_membro
    ADD CONSTRAINT uq_familia_membro UNIQUE (familia_id, usuario_id);

ALTER TABLE ONLY crescimento.foto
    ADD CONSTRAINT uq_foto_crianca_sha UNIQUE (crianca_id, sha256);

ALTER TABLE ONLY crescimento.marco_atingido
    ADD CONSTRAINT uq_marco_atingido UNIQUE (crianca_id, marco_id);

ALTER TABLE ONLY crescimento.vacina_aplicada
    ADD CONSTRAINT uq_vacina_aplicada UNIQUE (crianca_id, vacina_id);

ALTER TABLE ONLY crescimento.vacina_aplicada
    ADD CONSTRAINT vacina_aplicada_pkey PRIMARY KEY (id);

ALTER TABLE ONLY financa.banco
    ADD CONSTRAINT banco_pkey PRIMARY KEY (id);

ALTER TABLE ONLY financa.cartao
    ADD CONSTRAINT cartao_pkey PRIMARY KEY (id);

ALTER TABLE ONLY investimento.tb_carteira
    ADD CONSTRAINT tb_carteira_pkey PRIMARY KEY (id);

ALTER TABLE ONLY investimento.tb_investimento_renda_fixa
    ADD CONSTRAINT tb_investimento_renda_fixa_pkey PRIMARY KEY (id);

ALTER TABLE ONLY monitoramento.carro
    ADD CONSTRAINT carro_pkey PRIMARY KEY (codigo_veiculo, mes_referencia);

ALTER TABLE ONLY passagens.alerta
    ADD CONSTRAINT alerta_pkey PRIMARY KEY (chave);

ALTER TABLE ONLY passagens.preco
    ADD CONSTRAINT preco_origem_id_key UNIQUE (origem_id);

ALTER TABLE ONLY passagens.preco
    ADD CONSTRAINT preco_pkey PRIMARY KEY (id);

ALTER TABLE ONLY passagens.robo
    ADD CONSTRAINT robo_pkey PRIMARY KEY (id);

ALTER TABLE ONLY passagens.rota
    ADD CONSTRAINT rota_pkey PRIMARY KEY (nome);

ALTER TABLE ONLY public.categorias
    ADD CONSTRAINT categorias_nome_key UNIQUE (nome);

ALTER TABLE ONLY public.categorias
    ADD CONSTRAINT categorias_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.compra_parcela
    ADD CONSTRAINT compra_parcela_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.compra
    ADD CONSTRAINT compra_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.conta_lancamento
    ADD CONSTRAINT conta_lancamento_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.conta
    ADD CONSTRAINT conta_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.fatura_paga
    ADD CONSTRAINT fatura_paga_pkey PRIMARY KEY (pessoa_id, competencia);

ALTER TABLE ONLY public.geracao_mensal
    ADD CONSTRAINT geracao_mensal_mes_key UNIQUE (mes);

ALTER TABLE ONLY public.pessoa
    ADD CONSTRAINT pessoa_email_key UNIQUE (email);

ALTER TABLE ONLY public.pessoa
    ADD CONSTRAINT pessoa_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.rastreamento
    ADD CONSTRAINT rastreamento_codigo_key UNIQUE (codigo);

ALTER TABLE ONLY public.rastreamento_detalhe
    ADD CONSTRAINT rastreamento_detalhe_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.rastreamento
    ADD CONSTRAINT rastreamento_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.orcamento_cartao_mensal
    ADD CONSTRAINT orcamento_cartao_mensal_pkey PRIMARY KEY (pessoa_id, competencia);

ALTER TABLE ONLY public.renda_mensal
    ADD CONSTRAINT renda_mensal_pkey PRIMARY KEY (pessoa_id, competencia);

ALTER TABLE ONLY public.tipo_lancamento
    ADD CONSTRAINT tipo_lancamento_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.transacao
    ADD CONSTRAINT transacao_pkey PRIMARY KEY (id);

ALTER TABLE ONLY public.conta_lancamento
    ADD CONSTRAINT uq_lancamento_mes UNIQUE (conta_id, competencia);

CREATE INDEX ix_crianca_familia ON crescimento.crianca USING btree (familia_id);

CREATE INDEX ix_familia_membro_usuario ON crescimento.familia_membro USING btree (usuario_id);

CREATE INDEX ix_foto_crianca ON crescimento.foto USING btree (crianca_id, criada_em);

CREATE INDEX ix_foto_registro ON crescimento.foto USING btree (registro_id, ordem);

CREATE INDEX ix_medicao_crianca_data ON crescimento.medicao USING btree (crianca_id, data);

CREATE INDEX ix_registro_crianca_data ON crescimento.registro USING btree (crianca_id, data);

CREATE INDEX ix_registro_proxima_consulta ON crescimento.registro USING btree (crianca_id, proxima_consulta) WHERE (proxima_consulta IS NOT NULL);

CREATE UNIQUE INDEX uq_registro_album ON crescimento.registro USING btree (crianca_id, album_chave) WHERE (album_chave IS NOT NULL);

CREATE INDEX ix_preco_rota_em ON passagens.preco USING btree (rota, consultado_em);

CREATE INDEX ix_preco_trecho ON passagens.preco USING btree (rota, origem, destino, ida, volta, consultado_em);

CREATE UNIQUE INDEX ux_rota_id ON passagens.rota USING btree (id);

CREATE INDEX idx_categorias_ativo ON public.categorias USING btree (ativo);

CREATE INDEX idx_categorias_nome ON public.categorias USING btree (nome);

CREATE INDEX idx_compra_parcela_compra_id ON public.compra_parcela USING btree (compra_id);

CREATE INDEX idx_compra_parcela_dt_parcela ON public.compra_parcela USING btree (dt_parcela);

CREATE INDEX idx_compras_categoria_id ON public.compra USING btree (categoria_id);

CREATE INDEX ix_conta_pessoa ON public.conta USING btree (pessoa_id);

CREATE INDEX ix_lancamento_competencia ON public.conta_lancamento USING btree (competencia);

CREATE UNIQUE INDEX uq_pessoa_email ON public.pessoa USING btree (lower((email)::text));

ALTER TABLE ONLY crescimento.crianca
    ADD CONSTRAINT crianca_familia_id_fkey FOREIGN KEY (familia_id) REFERENCES crescimento.familia(id) ON DELETE CASCADE;

ALTER TABLE ONLY crescimento.familia_membro
    ADD CONSTRAINT familia_membro_familia_id_fkey FOREIGN KEY (familia_id) REFERENCES crescimento.familia(id) ON DELETE CASCADE;

ALTER TABLE ONLY crescimento.crianca
    ADD CONSTRAINT fk_crianca_foto FOREIGN KEY (foto_id) REFERENCES crescimento.foto(id) ON DELETE SET NULL;

ALTER TABLE ONLY crescimento.foto
    ADD CONSTRAINT foto_crianca_id_fkey FOREIGN KEY (crianca_id) REFERENCES crescimento.crianca(id) ON DELETE CASCADE;

ALTER TABLE ONLY crescimento.foto
    ADD CONSTRAINT foto_familia_id_fkey FOREIGN KEY (familia_id) REFERENCES crescimento.familia(id) ON DELETE CASCADE;

ALTER TABLE ONLY crescimento.foto
    ADD CONSTRAINT foto_registro_id_fkey FOREIGN KEY (registro_id) REFERENCES crescimento.registro(id) ON DELETE SET NULL;

ALTER TABLE ONLY crescimento.marco_atingido
    ADD CONSTRAINT marco_atingido_crianca_id_fkey FOREIGN KEY (crianca_id) REFERENCES crescimento.crianca(id) ON DELETE CASCADE;

ALTER TABLE ONLY crescimento.medicao
    ADD CONSTRAINT medicao_crianca_id_fkey FOREIGN KEY (crianca_id) REFERENCES crescimento.crianca(id) ON DELETE CASCADE;

ALTER TABLE ONLY crescimento.registro
    ADD CONSTRAINT registro_crianca_id_fkey FOREIGN KEY (crianca_id) REFERENCES crescimento.crianca(id) ON DELETE CASCADE;

ALTER TABLE ONLY crescimento.registro
    ADD CONSTRAINT registro_medicao_id_fkey FOREIGN KEY (medicao_id) REFERENCES crescimento.medicao(id) ON DELETE SET NULL;

ALTER TABLE ONLY crescimento.vacina_aplicada
    ADD CONSTRAINT vacina_aplicada_crianca_id_fkey FOREIGN KEY (crianca_id) REFERENCES crescimento.crianca(id) ON DELETE CASCADE;

ALTER TABLE ONLY financa.cartao
    ADD CONSTRAINT cartao_banco_id_fkey FOREIGN KEY (banco_id) REFERENCES financa.banco(id);

ALTER TABLE ONLY investimento.tb_investimento_renda_fixa
    ADD CONSTRAINT tb_investimento_renda_fixa_carteira_id_fkey FOREIGN KEY (carteira_id) REFERENCES investimento.tb_carteira(id);

ALTER TABLE ONLY public.compra
    ADD CONSTRAINT compra_cartao_id_fkey FOREIGN KEY (cartao_id) REFERENCES financa.cartao(id);

ALTER TABLE ONLY public.compra_parcela
    ADD CONSTRAINT compra_parcela_compra_id_fkey FOREIGN KEY (compra_id) REFERENCES public.compra(id);

ALTER TABLE ONLY public.conta
    ADD CONSTRAINT conta_categoria_id_fkey FOREIGN KEY (categoria_id) REFERENCES public.categorias(id);

ALTER TABLE ONLY public.conta_lancamento
    ADD CONSTRAINT conta_lancamento_conta_id_fkey FOREIGN KEY (conta_id) REFERENCES public.conta(id) ON DELETE CASCADE;

ALTER TABLE ONLY public.conta
    ADD CONSTRAINT conta_pessoa_id_fkey FOREIGN KEY (pessoa_id) REFERENCES public.pessoa(id);

ALTER TABLE ONLY public.fatura_paga
    ADD CONSTRAINT fatura_paga_pessoa_id_fkey FOREIGN KEY (pessoa_id) REFERENCES public.pessoa(id);

ALTER TABLE ONLY public.compra
    ADD CONSTRAINT fk_compras_categoria FOREIGN KEY (categoria_id) REFERENCES public.categorias(id) ON DELETE SET NULL;

ALTER TABLE ONLY public.rastreamento_detalhe
    ADD CONSTRAINT rastreamento_detalhe_rastreamento_id_fkey FOREIGN KEY (rastreamento_id) REFERENCES public.rastreamento(id);

ALTER TABLE ONLY public.orcamento_cartao_mensal
    ADD CONSTRAINT orcamento_cartao_mensal_pessoa_id_fkey FOREIGN KEY (pessoa_id) REFERENCES public.pessoa(id) ON DELETE CASCADE;

ALTER TABLE ONLY public.renda_mensal
    ADD CONSTRAINT renda_mensal_pessoa_id_fkey FOREIGN KEY (pessoa_id) REFERENCES public.pessoa(id);

ALTER TABLE ONLY public.transacao
    ADD CONSTRAINT transacao_pessoa_id_fkey FOREIGN KEY (pessoa_id) REFERENCES public.pessoa(id);

CREATE TABLE IF NOT EXISTS crescimento.exame (
    id            uuid PRIMARY KEY,
    familia_id    uuid NOT NULL REFERENCES crescimento.familia (id) ON DELETE CASCADE,
    crianca_id    uuid NOT NULL REFERENCES crescimento.crianca (id) ON DELETE CASCADE,
    titulo        varchar(120) NOT NULL,
    data          date NOT NULL,
    observacao    varchar(1000),
    nome_arquivo  varchar(200) NOT NULL,
    tipo          varchar(4) NOT NULL CHECK (tipo IN ('PDF', 'JPEG')),
    chave         varchar(200) NOT NULL,
    bytes         bigint NOT NULL,
    sha256        varchar(64) NOT NULL,
    enviado_por   bigint,
    criado_em     timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT uq_exame_crianca_sha UNIQUE (crianca_id, sha256)
);
CREATE INDEX IF NOT EXISTS ix_exame_crianca_data ON crescimento.exame (crianca_id, data DESC);

BEGIN;
SET LOCAL lock_timeout = '5s';

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_constraint
               WHERE conname = 'compra_cartao_id_fkey' AND conrelid = 'public.compra'::regclass
                 AND confrelid <> 'public.tipo_lancamento'::regclass) THEN
        ALTER TABLE public.compra DROP CONSTRAINT compra_cartao_id_fkey;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conname = 'compra_cartao_id_fkey' AND conrelid = 'public.compra'::regclass) THEN
        ALTER TABLE public.compra ADD CONSTRAINT compra_cartao_id_fkey
            FOREIGN KEY (cartao_id) REFERENCES public.tipo_lancamento (id) NOT VALID;
    END IF;
END $$;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_schema = 'public' AND table_name = 'compra' AND column_name = 'nm_cartao') THEN
        EXECUTE 'UPDATE public.compra c SET cartao_id = t.id FROM public.tipo_lancamento t '
             || 'WHERE c.cartao_id IS NULL AND upper(trim(t.nome)) = upper(trim(c.nm_cartao))';
    END IF;
END $$;

ALTER TABLE public.compra VALIDATE CONSTRAINT compra_cartao_id_fkey;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM public.pessoa GROUP BY upper(trim(nome)) HAVING count(*) > 1) THEN
        RAISE EXCEPTION 'Há pessoas com o mesmo nome; deixe os nomes únicos antes de aplicar este script';
    END IF;
END $$;
CREATE UNIQUE INDEX IF NOT EXISTS uq_pessoa_nome ON public.pessoa (upper(trim(nome)));

ALTER TABLE public.compra ADD COLUMN IF NOT EXISTS pessoa_id bigint;

CREATE OR REPLACE FUNCTION public.compra_preencher_pessoa() RETURNS trigger
    LANGUAGE plpgsql AS $$
BEGIN
    IF NEW.nm_pessoa_compra IS NOT NULL THEN
        NEW.pessoa_id := (SELECT p.id FROM public.pessoa p
                          WHERE upper(trim(p.nome)) = upper(trim(NEW.nm_pessoa_compra)));
        IF NEW.pessoa_id IS NULL THEN
            RAISE EXCEPTION 'Não existe pessoa cadastrada com o nome %', NEW.nm_pessoa_compra
                USING ERRCODE = 'foreign_key_violation';
        END IF;
    END IF;
    RETURN NEW;
END $$;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_schema = 'public' AND table_name = 'compra' AND column_name = 'nm_pessoa_compra') THEN
        EXECUTE 'UPDATE public.compra c SET pessoa_id = p.id FROM public.pessoa p '
             || 'WHERE c.pessoa_id IS NULL AND upper(trim(p.nome)) = upper(trim(c.nm_pessoa_compra))';
        EXECUTE 'ALTER TABLE public.compra ALTER COLUMN nm_pessoa_compra DROP NOT NULL';
        EXECUTE 'CREATE OR REPLACE TRIGGER compra_preencher_pessoa '
             || 'BEFORE INSERT OR UPDATE OF nm_pessoa_compra ON public.compra '
             || 'FOR EACH ROW EXECUTE FUNCTION public.compra_preencher_pessoa()';
    END IF;
END $$;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conname = 'compra_pessoa_id_fkey' AND conrelid = 'public.compra'::regclass) THEN
        ALTER TABLE public.compra ADD CONSTRAINT compra_pessoa_id_fkey
            FOREIGN KEY (pessoa_id) REFERENCES public.pessoa (id) NOT VALID;
    END IF;
END $$;
ALTER TABLE public.compra VALIDATE CONSTRAINT compra_pessoa_id_fkey;
ALTER TABLE public.compra ALTER COLUMN pessoa_id SET NOT NULL;
CREATE INDEX IF NOT EXISTS ix_compra_pessoa_id ON public.compra (pessoa_id);

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conname = 'uq_compra_parcela_numero' AND conrelid = 'public.compra_parcela'::regclass) THEN
        ALTER TABLE public.compra_parcela ADD CONSTRAINT uq_compra_parcela_numero UNIQUE (compra_id, nr_parcela);
    END IF;
    IF EXISTS (SELECT 1 FROM pg_constraint
               WHERE conname = 'compra_parcela_compra_id_fkey' AND conrelid = 'public.compra_parcela'::regclass
                 AND confdeltype <> 'c') THEN
        ALTER TABLE public.compra_parcela DROP CONSTRAINT compra_parcela_compra_id_fkey;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conname = 'compra_parcela_compra_id_fkey' AND conrelid = 'public.compra_parcela'::regclass) THEN
        ALTER TABLE public.compra_parcela ADD CONSTRAINT compra_parcela_compra_id_fkey
            FOREIGN KEY (compra_id) REFERENCES public.compra (id) ON DELETE CASCADE NOT VALID;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conname = 'ck_compra_parcela_numero' AND conrelid = 'public.compra_parcela'::regclass) THEN
        ALTER TABLE public.compra_parcela ADD CONSTRAINT ck_compra_parcela_numero CHECK (nr_parcela >= 1) NOT VALID;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conname = 'ck_compra_numero_parcelas' AND conrelid = 'public.compra'::regclass) THEN
        ALTER TABLE public.compra ADD CONSTRAINT ck_compra_numero_parcelas CHECK (nr_parcelas >= 1) NOT VALID;
    END IF;
END $$;
ALTER TABLE public.compra_parcela VALIDATE CONSTRAINT compra_parcela_compra_id_fkey;
ALTER TABLE public.compra_parcela VALIDATE CONSTRAINT ck_compra_parcela_numero;
ALTER TABLE public.compra VALIDATE CONSTRAINT ck_compra_numero_parcelas;

DROP INDEX IF EXISTS public.idx_compra_parcela_compra_id;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conname = 'compra_cartao_id_not_null' AND conrelid = 'public.compra'::regclass) THEN
        ALTER TABLE public.compra ADD CONSTRAINT compra_cartao_id_not_null NOT NULL cartao_id NOT VALID;
    END IF;
END $$;

COMMIT;

ANALYZE public.compra;
ANALYZE public.compra_parcela;

BEGIN;
SET LOCAL lock_timeout = '5s';
ALTER TABLE public.compra VALIDATE CONSTRAINT compra_cartao_id_not_null;
COMMIT;

BEGIN;
SET LOCAL lock_timeout = '5s';
DROP TRIGGER IF EXISTS compra_preencher_pessoa ON public.compra;
DROP FUNCTION IF EXISTS public.compra_preencher_pessoa();
DROP INDEX IF EXISTS public.idx_compra_pessoa;
ALTER TABLE public.compra DROP COLUMN IF EXISTS nm_pessoa_compra;
COMMIT;

BEGIN;
SET LOCAL lock_timeout = '5s';

DO $$
DECLARE
    regra record;
BEGIN
    FOR regra IN
        SELECT * FROM (VALUES
            ('public.renda_mensal', 'ck_renda_mensal_competencia_dia_1', 'CHECK (extract(day FROM competencia) = 1)'),
            ('public.fatura_paga', 'ck_fatura_paga_competencia_dia_1', 'CHECK (extract(day FROM competencia) = 1)'),
            ('public.conta', 'ck_conta_competencias_dia_1',
             'CHECK (extract(day FROM competencia_inicio) = 1 AND (competencia_fim IS NULL OR extract(day FROM competencia_fim) = 1))'),
            ('public.conta_lancamento', 'ck_conta_lancamento_competencia_dia_1', 'CHECK (extract(day FROM competencia) = 1)'),
            ('public.conta_lancamento', 'ck_conta_lancamento_pagamento', 'CHECK (paga = (data_pagamento IS NOT NULL))'),
            ('public.conta_lancamento', 'ck_conta_lancamento_numero_parcela', 'CHECK (numero_parcela IS NULL OR numero_parcela >= 1)'),
            ('public.categorias', 'ck_categorias_cor', 'CHECK (cor IS NULL OR cor ~ ''^#[0-9A-Fa-f]{6}$'')'),
            ('public.categorias', 'categorias_ativo_not_null', 'NOT NULL ativo')
        ) AS r(tabela, nome, definicao)
    LOOP
        IF NOT EXISTS (SELECT 1 FROM pg_constraint
                       WHERE conname = regra.nome AND conrelid = regra.tabela::regclass) THEN
            EXECUTE format('ALTER TABLE %s ADD CONSTRAINT %I %s NOT VALID', regra.tabela, regra.nome, regra.definicao);
        END IF;
    END LOOP;
END $$;

ALTER TABLE public.renda_mensal VALIDATE CONSTRAINT ck_renda_mensal_competencia_dia_1;
ALTER TABLE public.fatura_paga VALIDATE CONSTRAINT ck_fatura_paga_competencia_dia_1;
ALTER TABLE public.conta VALIDATE CONSTRAINT ck_conta_competencias_dia_1;
ALTER TABLE public.conta_lancamento VALIDATE CONSTRAINT ck_conta_lancamento_competencia_dia_1;
ALTER TABLE public.conta_lancamento VALIDATE CONSTRAINT ck_conta_lancamento_pagamento;
ALTER TABLE public.conta_lancamento VALIDATE CONSTRAINT ck_conta_lancamento_numero_parcela;
ALTER TABLE public.categorias VALIDATE CONSTRAINT ck_categorias_cor;
ALTER TABLE public.categorias VALIDATE CONSTRAINT categorias_ativo_not_null;

CREATE UNIQUE INDEX IF NOT EXISTS uq_carro_id ON monitoramento.carro (id);

COMMIT;

SET lock_timeout = '5s';

CREATE INDEX CONCURRENTLY IF NOT EXISTS ix_compra_cartao_id ON public.compra (cartao_id);
CREATE INDEX CONCURRENTLY IF NOT EXISTS ix_conta_categoria_id ON public.conta (categoria_id);

DROP INDEX CONCURRENTLY IF EXISTS public.idx_categorias_nome;
DROP INDEX CONCURRENTLY IF EXISTS public.idx_categorias_ativo;
ALTER TABLE public.pessoa DROP CONSTRAINT IF EXISTS pessoa_email_key;

DO $$
DECLARE
    invalidos text;
BEGIN
    SELECT string_agg(c.relname, ', ') INTO invalidos
    FROM pg_index i JOIN pg_class c ON c.oid = i.indexrelid
    WHERE NOT i.indisvalid AND c.relname IN ('ix_geracao_data', 'ix_compra_cartao_id', 'ix_conta_categoria_id');
    IF invalidos IS NOT NULL THEN
        RAISE EXCEPTION 'Índices que ficaram inválidos: %. Apague cada um com DROP INDEX CONCURRENTLY e rode o script de novo', invalidos;
    END IF;
END $$;

ANALYZE public.compra;
ANALYZE public.conta;

SET lock_timeout = '5s';

CREATE INDEX CONCURRENTLY IF NOT EXISTS ix_crianca_foto_id ON crescimento.crianca (foto_id);
CREATE INDEX CONCURRENTLY IF NOT EXISTS ix_foto_familia_id ON crescimento.foto (familia_id);
CREATE INDEX CONCURRENTLY IF NOT EXISTS ix_registro_medicao_id ON crescimento.registro (medicao_id);

DO $$
DECLARE
    invalidos text;
BEGIN
    SELECT string_agg(c.relname, ', ') INTO invalidos
    FROM pg_index i JOIN pg_class c ON c.oid = i.indexrelid
    WHERE NOT i.indisvalid AND c.relname IN ('ix_crianca_foto_id', 'ix_foto_familia_id', 'ix_registro_medicao_id');
    IF invalidos IS NOT NULL THEN
        RAISE EXCEPTION 'Índices que ficaram inválidos: %. Apague cada um com DROP INDEX CONCURRENTLY e rode o script de novo', invalidos;
    END IF;
END $$;

BEGIN;
SET LOCAL lock_timeout = '5s';

CREATE SCHEMA IF NOT EXISTS arquivo;

ALTER TABLE IF EXISTS public.transacao SET SCHEMA arquivo;
ALTER TABLE IF EXISTS public.lista_compra SET SCHEMA arquivo;
ALTER TABLE IF EXISTS public.rastreamento_detalhe SET SCHEMA arquivo;
ALTER TABLE IF EXISTS public.rastreamento SET SCHEMA arquivo;
ALTER TABLE IF EXISTS public.geracao_mensal SET SCHEMA arquivo;
ALTER TABLE IF EXISTS financa.cartao SET SCHEMA arquivo;
ALTER TABLE IF EXISTS financa.banco SET SCHEMA arquivo;
ALTER TABLE IF EXISTS investimento.tb_investimento_renda_fixa SET SCHEMA arquivo;
ALTER TABLE IF EXISTS investimento.tb_carteira SET SCHEMA arquivo;

DO $$
DECLARE
    esquema text;
BEGIN
    FOREACH esquema IN ARRAY ARRAY['financa', 'investimento'] LOOP
        IF EXISTS (SELECT 1 FROM pg_namespace WHERE nspname = esquema)
           AND NOT EXISTS (SELECT 1 FROM pg_class c JOIN pg_namespace n ON n.oid = c.relnamespace WHERE n.nspname = esquema)
           AND NOT EXISTS (SELECT 1 FROM pg_proc p JOIN pg_namespace n ON n.oid = p.pronamespace WHERE n.nspname = esquema)
           AND NOT EXISTS (SELECT 1 FROM pg_type t JOIN pg_namespace n ON n.oid = t.typnamespace WHERE n.nspname = esquema) THEN
            EXECUTE format('DROP SCHEMA %I', esquema);
        END IF;
    END LOOP;
END $$;

COMMIT;

BEGIN;
SET LOCAL lock_timeout = '5s';
DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_schema = 'public' AND table_name = 'compra' AND column_name = 'nm_cartao') THEN
        EXECUTE 'ALTER TABLE public.compra ALTER COLUMN nm_cartao DROP NOT NULL';
    END IF;
END $$;
COMMIT;

BEGIN;
SET LOCAL lock_timeout = '5s';
ALTER TABLE public.compra DROP COLUMN IF EXISTS nm_cartao;
COMMIT;

BEGIN;
SET LOCAL lock_timeout = '5s';

ALTER TABLE public.compra DROP CONSTRAINT IF EXISTS fk_compras_categoria;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conname = 'compra_categoria_id_fkey' AND conrelid = 'public.compra'::regclass) THEN
        ALTER TABLE public.compra ADD CONSTRAINT compra_categoria_id_fkey
            FOREIGN KEY (categoria_id) REFERENCES public.categorias (id) ON DELETE RESTRICT NOT VALID;
    END IF;
    IF EXISTS (SELECT 1 FROM pg_constraint
               WHERE conname = 'conta_categoria_id_fkey' AND conrelid = 'public.conta'::regclass
                 AND confdeltype <> 'r') THEN
        ALTER TABLE public.conta DROP CONSTRAINT conta_categoria_id_fkey;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conname = 'conta_categoria_id_fkey' AND conrelid = 'public.conta'::regclass) THEN
        ALTER TABLE public.conta ADD CONSTRAINT conta_categoria_id_fkey
            FOREIGN KEY (categoria_id) REFERENCES public.categorias (id) ON DELETE RESTRICT NOT VALID;
    END IF;
END $$;

ALTER TABLE public.compra VALIDATE CONSTRAINT compra_categoria_id_fkey;
ALTER TABLE public.conta VALIDATE CONSTRAINT conta_categoria_id_fkey;

COMMIT;

BEGIN;
SET LOCAL lock_timeout = '5s';

ALTER TABLE monitoramento.carro ADD COLUMN IF NOT EXISTS mes date
    GENERATED ALWAYS AS (
        CASE WHEN mes_referencia ~ '^(0[1-9]|1[0-2])/[0-9]{4}$'
             THEN make_date(substr(mes_referencia, 4, 4)::int, substr(mes_referencia, 1, 2)::int, 1)
        END) STORED;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM information_schema.columns
               WHERE table_schema = 'monitoramento' AND table_name = 'carro' AND column_name = 'valor'
                 AND (numeric_precision IS DISTINCT FROM 12 OR numeric_scale IS DISTINCT FROM 2)) THEN
        IF EXISTS (SELECT 1 FROM monitoramento.carro WHERE abs(valor) >= 10000000000) THEN
            RAISE EXCEPTION 'Há valor de carro que não cabe em numeric(12,2)';
        END IF;
        ALTER TABLE monitoramento.carro ALTER COLUMN valor TYPE numeric(12,2);
    END IF;
END $$;

COMMIT;

ANALYZE monitoramento.carro;

BEGIN;
SET LOCAL lock_timeout = '5s';

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'casa_app') THEN
        CREATE ROLE casa_app LOGIN;
    END IF;
END $$;

ALTER ROLE casa_app SET statement_timeout = '30s';
ALTER ROLE casa_app SET lock_timeout = '10s';
ALTER ROLE casa_app SET idle_in_transaction_session_timeout = '60s';

DO $$
BEGIN
    EXECUTE format('GRANT CONNECT ON DATABASE %I TO casa_app', current_database());
END $$;

GRANT USAGE ON SCHEMA public, crescimento, passagens, monitoramento TO casa_app;

GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA public, crescimento, passagens TO casa_app;
GRANT USAGE, SELECT ON ALL SEQUENCES IN SCHEMA public, crescimento, passagens TO casa_app;
GRANT SELECT ON ALL TABLES IN SCHEMA monitoramento TO casa_app;

ALTER DEFAULT PRIVILEGES FOR ROLE postgres IN SCHEMA public, crescimento, passagens
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO casa_app;
ALTER DEFAULT PRIVILEGES FOR ROLE postgres IN SCHEMA public, crescimento, passagens
    GRANT USAGE, SELECT ON SEQUENCES TO casa_app;
ALTER DEFAULT PRIVILEGES FOR ROLE postgres IN SCHEMA monitoramento
    GRANT SELECT ON TABLES TO casa_app;

COMMIT;

BEGIN;
SET LOCAL lock_timeout = '5s';

DO $$
DECLARE
    troca record;
BEGIN
    FOR troca IN
        SELECT * FROM (VALUES
            ('public', 'compra', 'nm_produto', 'produto'),
            ('public', 'compra', 'vl_produto', 'valor'),
            ('public', 'compra', 'dt_compra', 'data_compra'),
            ('public', 'compra', 'nr_parcelas', 'numero_parcelas'),
            ('public', 'compra', 'dt_cadastrato', 'criado_em'),
            ('public', 'compra_parcela', 'nr_parcela', 'numero'),
            ('public', 'compra_parcela', 'vl_parcela', 'valor'),
            ('public', 'compra_parcela', 'dt_parcela', 'data'),
            ('public', 'categorias', 'created_at', 'criado_em'),
            ('public', 'categorias', 'updated_at', 'atualizado_em'),
            ('public', 'conta', 'dt_cadastro', 'criado_em'),
            ('crescimento', 'foto', 'criada_em', 'criado_em'),
            ('passagens', 'alerta', 'em', 'criado_em')
        ) AS t(esquema, tabela, antigo, novo)
    LOOP
        IF EXISTS (SELECT 1 FROM information_schema.columns
                   WHERE table_schema = troca.esquema AND table_name = troca.tabela AND column_name = troca.antigo) THEN
            EXECUTE format('ALTER TABLE %I.%I RENAME COLUMN %I TO %I', troca.esquema, troca.tabela, troca.antigo, troca.novo);
        END IF;
    END LOOP;
END $$;

ALTER INDEX IF EXISTS public.idx_compra_parcela_dt_parcela RENAME TO ix_compra_parcela_data;

COMMIT;

BEGIN;
SET LOCAL lock_timeout = '5s';

CREATE SCHEMA IF NOT EXISTS precos;

CREATE TABLE IF NOT EXISTS precos.produto (
    id            bigint GENERATED ALWAYS AS IDENTITY,
    nome          varchar(80)   NOT NULL,
    ativo         boolean       NOT NULL DEFAULT true,
    termo_busca   varchar(120)  NOT NULL,
    deve_conter   text[]        NOT NULL DEFAULT '{}',
    nao_conter    text[]        NOT NULL DEFAULT '{}',
    preco_alvo    numeric(12,2),
    preco_minimo  numeric(12,2),
    queda_pct     smallint      NOT NULL DEFAULT 10,
    criado_em     timestamptz   NOT NULL DEFAULT now(),
    atualizado_em timestamptz   NOT NULL DEFAULT now(),
    CONSTRAINT produto_pkey PRIMARY KEY (id),
    CONSTRAINT produto_preco_alvo_positivo CHECK (preco_alvo > 0),
    CONSTRAINT produto_preco_minimo_positivo CHECK (preco_minimo > 0),
    CONSTRAINT produto_queda_pct_faixa CHECK (queda_pct BETWEEN 1 AND 90)
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_produto_nome ON precos.produto (lower(nome));

CREATE TABLE IF NOT EXISTS precos.preco (
    id            bigint GENERATED ALWAYS AS IDENTITY,
    produto_id    bigint        NOT NULL,
    preco         numeric(12,2) NOT NULL,
    loja          varchar(120),
    fonte         varchar(30)   NOT NULL,
    titulo        varchar(300),
    url           text,
    consultado_em timestamptz   NOT NULL DEFAULT now(),
    CONSTRAINT preco_pkey PRIMARY KEY (id),
    CONSTRAINT preco_produto_id_fkey FOREIGN KEY (produto_id) REFERENCES precos.produto (id) ON DELETE CASCADE,
    CONSTRAINT preco_preco_positivo CHECK (preco > 0)
);
CREATE INDEX IF NOT EXISTS ix_preco_produto_em ON precos.preco (produto_id, consultado_em);

CREATE TABLE IF NOT EXISTS precos.alerta (
    id         bigint GENERATED ALWAYS AS IDENTITY,
    produto_id bigint        NOT NULL,
    preco      numeric(12,2) NOT NULL,
    loja       varchar(120),
    url        text,
    motivos    varchar(500)  NOT NULL,
    criado_em  timestamptz   NOT NULL DEFAULT now(),
    CONSTRAINT alerta_pkey PRIMARY KEY (id),
    CONSTRAINT alerta_produto_id_fkey FOREIGN KEY (produto_id) REFERENCES precos.produto (id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS ix_alerta_produto_em ON precos.alerta (produto_id, criado_em);

CREATE TABLE IF NOT EXISTS precos.estado (
    produto_id          bigint        NOT NULL,
    ultimo_alerta_preco numeric(12,2),
    falhas_seguidas     integer       NOT NULL DEFAULT 0,
    falha_avisada       boolean       NOT NULL DEFAULT false,
    CONSTRAINT estado_pkey PRIMARY KEY (produto_id),
    CONSTRAINT estado_produto_id_fkey FOREIGN KEY (produto_id) REFERENCES precos.produto (id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS precos.robo (
    id              smallint     NOT NULL,
    sincronizado_em timestamptz  NOT NULL,
    intervalo_horas numeric(5,2) NOT NULL,
    CONSTRAINT robo_pkey PRIMARY KEY (id),
    CONSTRAINT robo_id_unico CHECK (id = 1)
);

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'robo_precos') THEN
        CREATE ROLE robo_precos LOGIN;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_roles WHERE rolname = 'casa_app') THEN
        CREATE ROLE casa_app LOGIN;
    END IF;
    EXECUTE format('GRANT CONNECT ON DATABASE %I TO robo_precos', current_database());
END $$;

ALTER ROLE robo_precos SET statement_timeout = '30s';
ALTER ROLE robo_precos SET idle_in_transaction_session_timeout = '60s';

GRANT USAGE ON SCHEMA precos TO robo_precos, casa_app;
GRANT SELECT ON precos.produto TO robo_precos;
GRANT SELECT, INSERT ON precos.preco, precos.alerta TO robo_precos;
GRANT SELECT, INSERT, UPDATE, DELETE ON precos.estado, precos.robo TO robo_precos;

GRANT SELECT, INSERT, UPDATE, DELETE ON ALL TABLES IN SCHEMA precos TO casa_app;
ALTER DEFAULT PRIVILEGES FOR ROLE postgres IN SCHEMA precos
    GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO casa_app;

COMMIT;

BEGIN;
SET LOCAL lock_timeout = '5s';

CREATE TABLE IF NOT EXISTS monitoramento.veiculo (
    id              uuid          NOT NULL DEFAULT uuidv7(),
    apelido         varchar(60)   NOT NULL,
    codigo_fipe     varchar(8)    NOT NULL,
    ano_modelo      varchar(10)   NOT NULL,
    marca           varchar(80)   NOT NULL,
    modelo          varchar(150)  NOT NULL,
    ano             smallint      NOT NULL,
    combustivel     varchar(30)   NOT NULL,
    placa           varchar(7),
    cor             varchar(30),
    motor           varchar(60),
    potencia_cv     smallint,
    cambio          varchar(30),
    consumo_cidade  numeric(4,1),
    consumo_estrada numeric(4,1),
    quilometragem   integer,
    observacoes     varchar(500),
    manual_url      varchar(500),
    criado_em       timestamptz   NOT NULL DEFAULT now(),
    atualizado_em   timestamptz   NOT NULL DEFAULT now(),
    CONSTRAINT veiculo_pkey PRIMARY KEY (id),
    CONSTRAINT veiculo_codigo_fipe_formato CHECK (codigo_fipe ~ '^[0-9]{6}-[0-9]$'),
    CONSTRAINT veiculo_ano_modelo_formato CHECK (ano_modelo ~ '^[0-9]{4,5}-[0-9]+$'),
    CONSTRAINT veiculo_placa_formato CHECK (placa ~ '^[A-Z]{3}[0-9][A-Z0-9][0-9]{2}$'),
    CONSTRAINT veiculo_potencia_positiva CHECK (potencia_cv > 0),
    CONSTRAINT veiculo_consumo_cidade_positivo CHECK (consumo_cidade > 0),
    CONSTRAINT veiculo_consumo_estrada_positivo CHECK (consumo_estrada > 0),
    CONSTRAINT veiculo_quilometragem_nao_negativa CHECK (quilometragem >= 0),
    CONSTRAINT veiculo_manual_url_http CHECK (manual_url ~ '^https?://')
);
CREATE UNIQUE INDEX IF NOT EXISTS ux_veiculo_codigo_fipe ON monitoramento.veiculo (codigo_fipe);

ALTER TABLE monitoramento.carro ADD COLUMN IF NOT EXISTS ano_modelo varchar(10);
ALTER TABLE monitoramento.carro DROP CONSTRAINT IF EXISTS carro_ano_modelo_formato;
ALTER TABLE monitoramento.carro
    ADD CONSTRAINT carro_ano_modelo_formato CHECK (ano_modelo ~ '^[0-9]{4,5}-[0-9]+$');
CREATE UNIQUE INDEX IF NOT EXISTS ux_carro_codigo_ano_modelo_mes
    ON monitoramento.carro (codigo_veiculo, ano_modelo, mes_referencia) NULLS NOT DISTINCT;

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_constraint
               WHERE conrelid = 'monitoramento.carro'::regclass AND conname = 'carro_pkey') THEN
        ALTER TABLE monitoramento.carro DROP CONSTRAINT carro_pkey;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conrelid = 'monitoramento.carro'::regclass AND contype = 'p') THEN
        ALTER TABLE monitoramento.carro ADD CONSTRAINT uq_carro_id PRIMARY KEY USING INDEX uq_carro_id;
    END IF;
END $$;

GRANT SELECT, INSERT, UPDATE, DELETE ON monitoramento.veiculo TO casa_app;
GRANT INSERT ON monitoramento.carro TO casa_app;

COMMIT;

BEGIN;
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

CREATE TABLE IF NOT EXISTS public.sistema_solar (
    id           smallint      NOT NULL,
    custo        numeric(12,2),
    instalado_em date,
    CONSTRAINT sistema_solar_pkey PRIMARY KEY (id),
    CONSTRAINT sistema_solar_linha_unica CHECK (id = 1),
    CONSTRAINT sistema_solar_custo_positivo CHECK (custo > 0)
);

GRANT SELECT, INSERT, UPDATE, DELETE ON public.sistema_solar TO casa_app;

COMMIT;

BEGIN;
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
    data_fim      date,
    hora          time,
    local         varchar(120),
    observacao    varchar(1000),
    alerta        varchar(15)   NOT NULL DEFAULT 'NO_DIA',
    concluido     boolean       NOT NULL DEFAULT false,
    repeticao     varchar(10)   NOT NULL DEFAULT 'NAO',
    repetir_ate   date,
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
COMMIT;

BEGIN;
SET LOCAL lock_timeout = '5s';

INSERT INTO public.categorias (nome, descricao)
SELECT 'Outros', 'Compras sem categoria'
WHERE NOT EXISTS (SELECT 1 FROM public.categorias WHERE upper(trim(nome)) = 'OUTROS');

UPDATE public.compra
SET categoria_id = (SELECT id FROM public.categorias WHERE upper(trim(nome)) = 'OUTROS' ORDER BY id LIMIT 1)
WHERE categoria_id IS NULL;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conname = 'compra_categoria_id_not_null' AND conrelid = 'public.compra'::regclass) THEN
        ALTER TABLE public.compra ADD CONSTRAINT compra_categoria_id_not_null NOT NULL categoria_id NOT VALID;
    END IF;
END
$$;

ALTER TABLE public.compra VALIDATE CONSTRAINT compra_categoria_id_not_null;
COMMIT;

BEGIN;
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
COMMIT;

BEGIN;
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
COMMIT;

BEGIN;
SET LOCAL lock_timeout = '5s';

ALTER TABLE public.compromisso ADD COLUMN IF NOT EXISTS data_fim date;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'compromisso_data_fim_depois_do_inicio') THEN
        ALTER TABLE public.compromisso ADD CONSTRAINT compromisso_data_fim_depois_do_inicio CHECK (data_fim > data);
    END IF;
END
$$;
COMMIT;

BEGIN;
SET LOCAL lock_timeout = '5s';

ALTER TABLE public.compromisso ADD COLUMN IF NOT EXISTS repeticao varchar(10) NOT NULL DEFAULT 'NAO';
ALTER TABLE public.compromisso ADD COLUMN IF NOT EXISTS repetir_ate date;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'compromisso_repeticao_check') THEN
        ALTER TABLE public.compromisso
            ADD CONSTRAINT compromisso_repeticao_check CHECK (repeticao IN ('NAO', 'SEMANAL', 'MENSAL', 'ANUAL'));
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'compromisso_repeticao_sem_periodo') THEN
        ALTER TABLE public.compromisso
            ADD CONSTRAINT compromisso_repeticao_sem_periodo CHECK (repeticao = 'NAO' OR data_fim IS NULL);
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'compromisso_repetir_ate_valido') THEN
        ALTER TABLE public.compromisso
            ADD CONSTRAINT compromisso_repetir_ate_valido
            CHECK (repetir_ate IS NULL OR (repeticao <> 'NAO' AND repetir_ate >= data));
    END IF;
END
$$;
COMMIT;

BEGIN;
SET LOCAL lock_timeout = '5s';

ALTER TABLE public.pessoa ADD COLUMN IF NOT EXISTS tarifa_energia numeric(6,4);

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'pessoa_tarifa_energia_positiva') THEN
        ALTER TABLE public.pessoa
            ADD CONSTRAINT pessoa_tarifa_energia_positiva CHECK (tarifa_energia IS NULL OR tarifa_energia > 0);
    END IF;
END
$$;
COMMIT;

BEGIN;
SET LOCAL lock_timeout = '5s';

ALTER TABLE public.compra ADD COLUMN IF NOT EXISTS cadastrada_por_id bigint;
ALTER TABLE public.compra ADD COLUMN IF NOT EXISTS divisao_id uuid;

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint WHERE conname = 'compra_cadastrada_por_id_fkey') THEN
        ALTER TABLE public.compra ADD CONSTRAINT compra_cadastrada_por_id_fkey
            FOREIGN KEY (cadastrada_por_id) REFERENCES public.pessoa (id) ON DELETE SET NULL;
    END IF;
END
$$;

CREATE INDEX IF NOT EXISTS compra_cadastrada_por_id_idx ON public.compra (cadastrada_por_id);
CREATE INDEX IF NOT EXISTS compra_divisao_id_idx ON public.compra (divisao_id) WHERE divisao_id IS NOT NULL;
COMMIT;

BEGIN;
SET LOCAL lock_timeout = '5s';

DO $$
BEGIN
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conname = 'ck_compra_numero_parcelas_maximo' AND conrelid = 'public.compra'::regclass) THEN
        ALTER TABLE public.compra ADD CONSTRAINT ck_compra_numero_parcelas_maximo CHECK (numero_parcelas <= 120) NOT VALID;
    END IF;
    IF NOT EXISTS (SELECT 1 FROM pg_constraint
                   WHERE conname = 'ck_conta_total_parcelas_maximo' AND conrelid = 'public.conta'::regclass) THEN
        ALTER TABLE public.conta ADD CONSTRAINT ck_conta_total_parcelas_maximo CHECK (total_parcelas IS NULL OR total_parcelas <= 600) NOT VALID;
    END IF;
END
$$;

ALTER TABLE public.compra VALIDATE CONSTRAINT ck_compra_numero_parcelas_maximo;
ALTER TABLE public.conta VALIDATE CONSTRAINT ck_conta_total_parcelas_maximo;
COMMIT;

SET lock_timeout = '5s';

CREATE UNIQUE INDEX CONCURRENTLY IF NOT EXISTS uq_tipo_lancamento_nome ON public.tipo_lancamento (upper(btrim(nome)));

DO $$
BEGIN
    IF EXISTS (SELECT 1 FROM pg_index i JOIN pg_class c ON c.oid = i.indexrelid
               WHERE NOT i.indisvalid AND c.relname = 'uq_tipo_lancamento_nome') THEN
        RAISE EXCEPTION 'O índice uq_tipo_lancamento_nome ficou inválido (há cartões com o mesmo nome). Junte os cartões repetidos, apague o índice com DROP INDEX CONCURRENTLY e rode o script de novo';
    END IF;
END $$;

BEGIN;
SET LOCAL lock_timeout = '5s';

INSERT INTO public.cartao_fatura_paga (cartao_id, competencia, data_pagamento)
SELECT c.cartao_id, fp.competencia, min(fp.data_pagamento)
FROM public.fatura_paga fp
JOIN public.compra c ON c.pessoa_id = fp.pessoa_id
JOIN public.compra_parcela cp ON cp.compra_id = c.id
    AND cp.data >= fp.competencia AND cp.data < fp.competencia + interval '1 month'
GROUP BY c.cartao_id, fp.competencia
ON CONFLICT (cartao_id, competencia) DO NOTHING;
COMMIT;

BEGIN;
SET LOCAL lock_timeout = '5s';

CREATE TABLE IF NOT EXISTS monitoramento.veiculo_cuidado (
    id            uuid         NOT NULL DEFAULT uuidv7(),
    veiculo_id    uuid         NOT NULL,
    tipo          varchar(15)  NOT NULL,
    nome          varchar(60),
    proxima_data  date,
    proxima_km    integer,
    feito_em      date,
    criado_em     timestamptz  NOT NULL DEFAULT now(),
    atualizado_em timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT veiculo_cuidado_pkey PRIMARY KEY (id),
    CONSTRAINT veiculo_cuidado_veiculo_id_fkey FOREIGN KEY (veiculo_id)
        REFERENCES monitoramento.veiculo (id) ON DELETE CASCADE,
    CONSTRAINT veiculo_cuidado_tipo_valido CHECK (tipo IN ('IPVA', 'LICENCIAMENTO', 'SEGURO', 'REVISAO', 'OUTRO')),
    CONSTRAINT veiculo_cuidado_outro_com_nome CHECK (tipo <> 'OUTRO' OR nome IS NOT NULL),
    CONSTRAINT veiculo_cuidado_km_so_na_revisao CHECK (proxima_km IS NULL OR (tipo = 'REVISAO' AND proxima_km > 0))
);
CREATE INDEX IF NOT EXISTS ix_veiculo_cuidado_veiculo ON monitoramento.veiculo_cuidado (veiculo_id);

CREATE TABLE IF NOT EXISTS monitoramento.veiculo_quilometragem (
    id         uuid         NOT NULL DEFAULT uuidv7(),
    veiculo_id uuid         NOT NULL,
    data       date,
    km         integer      NOT NULL,
    criado_em  timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT veiculo_quilometragem_pkey PRIMARY KEY (id),
    CONSTRAINT veiculo_quilometragem_veiculo_id_fkey FOREIGN KEY (veiculo_id)
        REFERENCES monitoramento.veiculo (id) ON DELETE CASCADE,
    CONSTRAINT veiculo_quilometragem_nao_negativa CHECK (km >= 0)
);
CREATE INDEX IF NOT EXISTS ix_veiculo_quilometragem_veiculo ON monitoramento.veiculo_quilometragem (veiculo_id, criado_em);

INSERT INTO monitoramento.veiculo_quilometragem (veiculo_id, data, km)
SELECT v.id, NULL, v.quilometragem
FROM monitoramento.veiculo v
WHERE v.quilometragem IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM monitoramento.veiculo_quilometragem q WHERE q.veiculo_id = v.id);

GRANT SELECT, INSERT, UPDATE, DELETE ON monitoramento.veiculo_cuidado TO casa_app;
GRANT SELECT, INSERT, DELETE ON monitoramento.veiculo_quilometragem TO casa_app;

CREATE TABLE IF NOT EXISTS monitoramento.veiculo_cuidado_feito (
    id         uuid          NOT NULL DEFAULT uuidv7(),
    cuidado_id uuid          NOT NULL,
    data       date          NOT NULL,
    valor      numeric(12,2),
    criado_em  timestamptz   NOT NULL DEFAULT now(),
    CONSTRAINT veiculo_cuidado_feito_pkey PRIMARY KEY (id),
    CONSTRAINT veiculo_cuidado_feito_cuidado_id_fkey FOREIGN KEY (cuidado_id)
        REFERENCES monitoramento.veiculo_cuidado (id) ON DELETE CASCADE,
    CONSTRAINT veiculo_cuidado_feito_valor_nao_negativo CHECK (valor >= 0)
);
CREATE INDEX IF NOT EXISTS ix_veiculo_cuidado_feito_cuidado ON monitoramento.veiculo_cuidado_feito (cuidado_id, data);

INSERT INTO monitoramento.veiculo_cuidado_feito (cuidado_id, data)
SELECT c.id, c.feito_em
FROM monitoramento.veiculo_cuidado c
WHERE c.feito_em IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM monitoramento.veiculo_cuidado_feito f WHERE f.cuidado_id = c.id);

GRANT SELECT, INSERT, UPDATE, DELETE ON monitoramento.veiculo_cuidado_feito TO casa_app;

CREATE TABLE IF NOT EXISTS crescimento.consulta_marcada (
    id            uuid        NOT NULL DEFAULT uuidv7(),
    crianca_id    uuid        NOT NULL,
    data          date        NOT NULL,
    hora          time,
    profissional  varchar(80),
    origem_id     uuid,
    registro_id   uuid,
    criado_por    bigint,
    criado_em     timestamptz NOT NULL DEFAULT now(),
    atualizado_em timestamptz NOT NULL DEFAULT now(),
    CONSTRAINT consulta_marcada_pkey PRIMARY KEY (id),
    CONSTRAINT consulta_marcada_crianca_id_fkey FOREIGN KEY (crianca_id)
        REFERENCES crescimento.crianca (id) ON DELETE CASCADE,
    CONSTRAINT consulta_marcada_origem_id_fkey FOREIGN KEY (origem_id)
        REFERENCES crescimento.registro (id) ON DELETE CASCADE,
    CONSTRAINT consulta_marcada_registro_id_fkey FOREIGN KEY (registro_id)
        REFERENCES crescimento.registro (id) ON DELETE SET NULL
);
CREATE INDEX IF NOT EXISTS ix_consulta_marcada_crianca_data ON crescimento.consulta_marcada (crianca_id, data);
CREATE INDEX IF NOT EXISTS ix_consulta_marcada_origem ON crescimento.consulta_marcada (origem_id);
CREATE INDEX IF NOT EXISTS ix_consulta_marcada_registro ON crescimento.consulta_marcada (registro_id);

INSERT INTO crescimento.consulta_marcada (crianca_id, data, profissional, origem_id, criado_por)
SELECT DISTINCT ON (r.crianca_id, r.proxima_consulta)
       r.crianca_id, r.proxima_consulta, r.profissional, r.id, r.criado_por
FROM crescimento.registro r
WHERE r.tipo = 'CONSULTA'
  AND r.proxima_consulta >= current_date - 60
  AND NOT r.retorno_realizado
  AND NOT EXISTS (SELECT 1 FROM crescimento.registro feita
                  WHERE feita.crianca_id = r.crianca_id AND feita.tipo = 'CONSULTA' AND feita.id <> r.id
                    AND feita.data > r.data AND feita.data >= r.proxima_consulta - 7)
  AND NOT EXISTS (SELECT 1 FROM crescimento.consulta_marcada m
                  WHERE m.crianca_id = r.crianca_id AND m.data = r.proxima_consulta)
ORDER BY r.crianca_id, r.proxima_consulta, r.criado_em;

CREATE TABLE IF NOT EXISTS crescimento.pergunta_consulta (
    id         uuid         NOT NULL DEFAULT uuidv7(),
    crianca_id uuid         NOT NULL,
    texto      varchar(300) NOT NULL,
    feita      boolean      NOT NULL DEFAULT false,
    criado_por bigint,
    criado_em  timestamptz  NOT NULL DEFAULT now(),
    CONSTRAINT pergunta_consulta_pkey PRIMARY KEY (id),
    CONSTRAINT pergunta_consulta_crianca_id_fkey FOREIGN KEY (crianca_id)
        REFERENCES crescimento.crianca (id) ON DELETE CASCADE
);
CREATE INDEX IF NOT EXISTS ix_pergunta_consulta_crianca ON crescimento.pergunta_consulta (crianca_id, criado_em);

GRANT SELECT, INSERT, UPDATE, DELETE ON crescimento.consulta_marcada, crescimento.pergunta_consulta TO casa_app;
COMMIT;

BEGIN;
SET LOCAL lock_timeout = '5s';

CREATE TABLE IF NOT EXISTS public.compromisso_data_pulada (
    compromisso_id uuid NOT NULL,
    data           date NOT NULL,
    CONSTRAINT compromisso_data_pulada_pkey PRIMARY KEY (compromisso_id, data),
    CONSTRAINT compromisso_data_pulada_compromisso_id_fkey FOREIGN KEY (compromisso_id)
        REFERENCES public.compromisso (id) ON DELETE CASCADE
);

GRANT SELECT, INSERT, DELETE ON public.compromisso_data_pulada TO casa_app;
COMMIT;

BEGIN;
SET LOCAL lock_timeout = '5s';

CREATE TABLE IF NOT EXISTS passagens.compra (
    id             bigint GENERATED ALWAYS AS IDENTITY,
    rota_id        bigint,
    rota           varchar(120)  NOT NULL,
    origem         varchar(3)    NOT NULL,
    destino        varchar(3)    NOT NULL,
    ida            date          NOT NULL,
    volta          date,
    companhia      varchar(200),
    valor_pago     numeric(12,2) NOT NULL,
    media_da_epoca integer,
    comprado_por   bigint,
    comprado_em    timestamptz   NOT NULL,
    compromisso_id uuid,
    agenda_origem  varchar(3),
    agenda_destino varchar(3),
    agenda_ida     date,
    agenda_volta   date,
    CONSTRAINT compra_passagem_pkey PRIMARY KEY (id),
    CONSTRAINT compra_passagem_rota_id_fkey FOREIGN KEY (rota_id) REFERENCES passagens.rota (id) ON DELETE SET NULL,
    CONSTRAINT compra_passagem_comprado_por_fkey FOREIGN KEY (comprado_por) REFERENCES public.pessoa (id) ON DELETE SET NULL,
    CONSTRAINT compra_passagem_compromisso_id_fkey FOREIGN KEY (compromisso_id)
        REFERENCES public.compromisso (id) ON DELETE SET NULL DEFERRABLE INITIALLY DEFERRED,
    CONSTRAINT compra_passagem_valor_positivo CHECK (valor_pago > 0),
    CONSTRAINT compra_passagem_volta_depois_da_ida CHECK (volta >= ida)
);
CREATE INDEX IF NOT EXISTS ix_compra_passagem_rota ON passagens.compra (rota_id);
CREATE INDEX IF NOT EXISTS ix_compra_passagem_comprado_por ON passagens.compra (comprado_por);
CREATE INDEX IF NOT EXISTS ix_compra_passagem_compromisso ON passagens.compra (compromisso_id);

GRANT SELECT, INSERT, UPDATE, DELETE ON passagens.compra TO casa_app;
COMMIT;

CREATE TABLE IF NOT EXISTS precos.compra (
    id             bigint GENERATED ALWAYS AS IDENTITY,
    produto_id     bigint,
    produto        varchar(80)   NOT NULL,
    loja           varchar(120),
    valor_pago     numeric(12,2) NOT NULL,
    media_da_epoca numeric(12,2),
    comprado_por   bigint,
    comprado_em    date          NOT NULL,
    vigiar_ate     date,
    CONSTRAINT compra_produto_pkey PRIMARY KEY (id),
    CONSTRAINT compra_produto_produto_id_fkey FOREIGN KEY (produto_id) REFERENCES precos.produto (id) ON DELETE SET NULL,
    CONSTRAINT compra_produto_comprado_por_fkey FOREIGN KEY (comprado_por) REFERENCES public.pessoa (id) ON DELETE SET NULL,
    CONSTRAINT compra_produto_valor_positivo CHECK (valor_pago > 0)
);
CREATE INDEX IF NOT EXISTS ix_compra_produto_produto ON precos.compra (produto_id);
CREATE INDEX IF NOT EXISTS ix_compra_produto_comprado_por ON precos.compra (comprado_por);
CREATE UNIQUE INDEX IF NOT EXISTS ux_compra_produto_vigia ON precos.compra (produto_id) WHERE vigiar_ate IS NOT NULL;

GRANT SELECT, INSERT, UPDATE, DELETE ON precos.compra TO casa_app;
