CREATE TABLE conta (
    id                     BIGSERIAL    PRIMARY KEY,
    usuario_id             BIGINT       NOT NULL,
    nome                   VARCHAR(60)  NOT NULL,
    tipo                   VARCHAR(20)  NOT NULL,
    saldo_inicial_centavos BIGINT       NOT NULL DEFAULT 0,
    criada_em              TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_conta_tipo CHECK (tipo IN ('CORRENTE', 'POUPANCA', 'CARTEIRA'))
);

CREATE INDEX idx_conta_usuario ON conta (usuario_id);

CREATE TABLE transacao (
    id             BIGSERIAL    PRIMARY KEY,
    usuario_id     BIGINT       NOT NULL,
    conta_id       BIGINT       NOT NULL REFERENCES conta (id),
    descricao      VARCHAR(120) NOT NULL,
    valor_centavos BIGINT       NOT NULL,
    natureza       VARCHAR(10)  NOT NULL,
    categoria      VARCHAR(20)  NOT NULL,
    data           DATE         NOT NULL,
    criada_em      TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_transacao_valor    CHECK (valor_centavos > 0),
    CONSTRAINT ck_transacao_natureza CHECK (natureza IN ('RECEITA', 'DESPESA'))
);

CREATE INDEX idx_transacao_usuario_data ON transacao (usuario_id, data);
CREATE INDEX idx_transacao_conta        ON transacao (conta_id);
