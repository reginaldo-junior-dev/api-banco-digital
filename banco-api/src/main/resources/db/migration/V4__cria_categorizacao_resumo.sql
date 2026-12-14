-- Idempotência do consumer de categorização (seção 8.3).
CREATE TABLE evento_processado (
    evento_id      uuid        NOT NULL,
    consumidor     varchar(40) NOT NULL,
    processado_em  timestamptz NOT NULL,
    PRIMARY KEY (evento_id, consumidor)
);

-- Cache da análise em texto do resumo mensal (seção 8.4).
CREATE TABLE resumo_mensal (
    id             uuid        PRIMARY KEY,
    conta_id       uuid        NOT NULL REFERENCES conta (id),
    mes            char(7)     NOT NULL,
    analise        text        NOT NULL,
    gerada_por_ia  boolean     NOT NULL,
    gerado_em      timestamptz NOT NULL,
    UNIQUE (conta_id, mes)
);

ALTER TABLE lancamento
    ADD CONSTRAINT ck_lancamento_categoria CHECK (categoria IN ('ALIMENTACAO', 'TRANSPORTE', 'MORADIA', 'CONTAS',
        'SAUDE', 'EDUCACAO', 'LAZER', 'COMPRAS', 'TRANSFERENCIA_PESSOAL', 'OUTROS', 'RECEITA', 'SAQUE')),
    ADD CONSTRAINT ck_lancamento_categoria_origem CHECK (categoria_origem IN ('IA', 'REGRA', 'USUARIO'));
