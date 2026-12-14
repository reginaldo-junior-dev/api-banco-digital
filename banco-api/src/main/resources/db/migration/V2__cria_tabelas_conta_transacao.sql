CREATE TABLE conta (
    id               uuid          PRIMARY KEY,
    usuario_id       uuid          NOT NULL UNIQUE REFERENCES usuario (id),
    agencia          char(4)       NOT NULL,
    numero           char(8)       NOT NULL UNIQUE,
    saldo            numeric(15,2) NOT NULL CHECK (saldo >= 0),
    status           varchar(12)   NOT NULL CHECK (status IN ('ATIVA', 'BLOQUEADA')),
    motivo_bloqueio  varchar(200),
    criada_em        timestamptz   NOT NULL
);

CREATE TABLE chave_pix (
    id         uuid         PRIMARY KEY,
    conta_id   uuid         NOT NULL REFERENCES conta (id),
    tipo       varchar(10)  NOT NULL CHECK (tipo IN ('CPF', 'EMAIL', 'TELEFONE', 'ALEATORIA')),
    valor      varchar(160) NOT NULL UNIQUE,
    criada_em  timestamptz  NOT NULL
);

CREATE INDEX idx_chave_pix_conta ON chave_pix (conta_id);

CREATE TABLE transacao (
    id                uuid          PRIMARY KEY,
    natureza          varchar(10)   NOT NULL CHECK (natureza IN ('DEPOSITO', 'SAQUE', 'PIX')),
    valor             numeric(15,2) NOT NULL,
    descricao         varchar(140),
    conta_origem_id   uuid          REFERENCES conta (id),
    conta_destino_id  uuid          REFERENCES conta (id),
    criada_em         timestamptz   NOT NULL
);

CREATE TABLE lancamento (
    id                uuid          PRIMARY KEY,
    transacao_id      uuid          NOT NULL REFERENCES transacao (id),
    conta_id          uuid          NOT NULL REFERENCES conta (id),
    tipo              varchar(7)    NOT NULL CHECK (tipo IN ('CREDITO', 'DEBITO')),
    tipo_movimento    varchar(12)   NOT NULL CHECK (tipo_movimento IN ('DEPOSITO', 'SAQUE', 'PIX_ENVIADO', 'PIX_RECEBIDO')),
    valor             numeric(15,2) NOT NULL CHECK (valor > 0),
    saldo_apos        numeric(15,2) NOT NULL,
    categoria         varchar(25),
    categoria_origem  varchar(10),
    criado_em         timestamptz   NOT NULL,
    atualizado_em     timestamptz   NOT NULL
);

CREATE INDEX idx_lancamento_conta_criado ON lancamento (conta_id, criado_em DESC);

CREATE TABLE chave_idempotencia (
    chave            uuid        NOT NULL,
    usuario_id       uuid        NOT NULL REFERENCES usuario (id),
    hash_requisicao  char(64)    NOT NULL,
    status_http      int         NOT NULL,
    corpo_resposta   jsonb       NOT NULL,
    criada_em        timestamptz NOT NULL,
    PRIMARY KEY (chave, usuario_id)
);
