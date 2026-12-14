CREATE TABLE notificacao (
    id                  uuid         PRIMARY KEY,
    evento_id           uuid         NOT NULL,
    lancamento_id       uuid         NOT NULL,
    destinatario_email  varchar(160) NOT NULL,
    assunto             varchar(200) NOT NULL,
    corpo               text         NOT NULL,
    enviada_em          timestamptz  NOT NULL,
    UNIQUE (evento_id, lancamento_id)
);

CREATE TABLE evento_processado (
    evento_id      uuid        NOT NULL,
    consumidor     varchar(40) NOT NULL,
    processado_em  timestamptz NOT NULL,
    PRIMARY KEY (evento_id, consumidor)
);
