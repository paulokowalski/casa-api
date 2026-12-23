SET LOCAL lock_timeout = '5s';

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
