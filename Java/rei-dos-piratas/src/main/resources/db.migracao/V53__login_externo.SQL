-- V53: Login com Google (OpenID Connect).
-- Cliente que entra so pelo Google nao tem senha; a regra "senha ou login externo" fica no dominio.
ALTER TABLE CLIENTES ALTER COLUMN senha DROP NOT NULL;

-- Vinculo do cliente com a conta no provedor, identificada pelo "sub" (nunca pelo e-mail).
CREATE TABLE CLIENTES_LOGIN_EXTERNO (
    cliente_id BIGINT       NOT NULL,
    provedor   VARCHAR(20)  NOT NULL,
    sujeito    VARCHAR(255) NOT NULL,
    CONSTRAINT pk_clientes_login_externo PRIMARY KEY (cliente_id, provedor),
    CONSTRAINT fk_clientes_login_externo_cliente FOREIGN KEY (cliente_id) REFERENCES CLIENTES(id),
    CONSTRAINT uk_clientes_login_externo_sujeito UNIQUE (provedor, sujeito),
    CONSTRAINT ck_clientes_login_externo_provedor CHECK (provedor IN ('GOOGLE'))
);

-- Login externo que ainda nao virou conta/sessao (completar cadastro ou confirmar vinculo com a senha).
-- Guarda so o hash do token entregue ao navegador; uso unico e prazo curto.
CREATE TABLE AUTH_LOGIN_EXTERNO_PENDENTE (
    id               UUID         PRIMARY KEY,
    etapa            VARCHAR(30)  NOT NULL,
    provedor         VARCHAR(20)  NOT NULL,
    sujeito          VARCHAR(255) NOT NULL,
    email            VARCHAR(255) NOT NULL,
    email_verificado BOOLEAN      NOT NULL,
    nome             VARCHAR(255),
    token_hash       VARCHAR(64)  NOT NULL,
    criado_em        TIMESTAMP WITH TIME ZONE NOT NULL,
    expira_em        TIMESTAMP WITH TIME ZONE NOT NULL,
    CONSTRAINT uk_login_externo_pendente_sujeito UNIQUE (provedor, sujeito),
    CONSTRAINT uk_login_externo_pendente_token UNIQUE (token_hash),
    CONSTRAINT ck_login_externo_pendente_etapa CHECK (etapa IN ('COMPLETAR_CADASTRO', 'CONFIRMAR_VINCULO')),
    CONSTRAINT ck_login_externo_pendente_provedor CHECK (provedor IN ('GOOGLE')),
    CONSTRAINT ck_login_externo_pendente_prazo CHECK (expira_em > criado_em)
);
