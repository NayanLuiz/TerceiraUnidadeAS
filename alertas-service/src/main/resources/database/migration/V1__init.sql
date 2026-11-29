-- alertas-service — schema inicial (docs/06-modelo-de-dados.md)
-- Sem FK entre as tabelas: orçamento, gasto e alerta se relacionam por (usuario_id, categoria, ano_mes).

CREATE TABLE orcamento (
    id              BIGSERIAL   PRIMARY KEY,
    usuario_id      BIGINT      NOT NULL,
    categoria       VARCHAR(20) NOT NULL,
    limite_centavos BIGINT      NOT NULL,
    criado_em       TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT uk_orcamento_usuario_categoria UNIQUE (usuario_id, categoria),
    CONSTRAINT ck_orcamento_limite            CHECK (limite_centavos > 0),
    CONSTRAINT ck_orcamento_categoria         CHECK (categoria <> 'SALARIO')
);

CREATE TABLE gasto_mensal (
    usuario_id     BIGINT      NOT NULL,
    categoria      VARCHAR(20) NOT NULL,
    ano_mes        CHAR(7)     NOT NULL,              -- 'AAAA-MM'
    total_centavos BIGINT      NOT NULL DEFAULT 0,
    atualizado_em  TIMESTAMPTZ NOT NULL DEFAULT now(),
    PRIMARY KEY (usuario_id, categoria, ano_mes),
    CONSTRAINT ck_gasto_total CHECK (total_centavos >= 0)
);

CREATE TABLE alerta (
    id           BIGSERIAL    PRIMARY KEY,
    usuario_id   BIGINT       NOT NULL,
    tipo         VARCHAR(20)  NOT NULL,
    categoria    VARCHAR(20)  NOT NULL,
    ano_mes      CHAR(7)      NOT NULL,
    mensagem     VARCHAR(255) NOT NULL,
    transacao_id BIGINT       NOT NULL,               -- referência lógica ao transacoes-service
    lido         BOOLEAN      NOT NULL DEFAULT false,
    criado_em    TIMESTAMPTZ  NOT NULL DEFAULT now(),
    CONSTRAINT ck_alerta_tipo CHECK (tipo IN ('PROXIMO_DO_TETO', 'TETO_ESTOURADO', 'GASTO_ALTO'))
);

CREATE INDEX idx_alerta_usuario_lido ON alerta (usuario_id, lido, criado_em DESC);

CREATE TABLE evento_processado (
    event_id      UUID        PRIMARY KEY,
    tipo          VARCHAR(30) NOT NULL,
    processado_em TIMESTAMPTZ NOT NULL DEFAULT now()
);
