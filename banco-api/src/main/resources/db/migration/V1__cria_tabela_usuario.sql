CREATE TABLE usuario (
    id          uuid         PRIMARY KEY,
    nome        varchar(120) NOT NULL,
    cpf         char(11)     UNIQUE,
    email       varchar(160) NOT NULL UNIQUE,
    senha_hash  varchar(100) NOT NULL,
    perfil      varchar(10)  NOT NULL CHECK (perfil IN ('CLIENTE', 'ADMIN')),
    criado_em   timestamptz  NOT NULL
);
