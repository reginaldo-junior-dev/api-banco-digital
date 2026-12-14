CREATE TABLE outbox_evento (
    id            uuid        PRIMARY KEY,
    tipo          varchar(40) NOT NULL,
    routing_key   varchar(60) NOT NULL,
    payload       jsonb       NOT NULL,
    criado_em     timestamptz NOT NULL,
    publicado_em  timestamptz,
    tentativas    int         NOT NULL DEFAULT 0
);

-- Só os pendentes interessam ao publisher.
CREATE INDEX idx_outbox_pendentes ON outbox_evento (criado_em) WHERE publicado_em IS NULL;
