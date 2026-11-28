# 06 — Modelo de dados

Cada serviço tem seu banco PostgreSQL. O schema é criado por migrations Flyway em `src/main/resources/database/migration/` (`V1__init.sql`, `V2__...`). O Hibernate roda com `ddl-auto: validate`: ele só confere se as entidades batem com o schema e nunca altera tabelas.

Não existem chaves estrangeiras entre bancos. Quando o `alertas-service` guarda `transacao_id`, é uma **referência lógica**, sem FK.

---

## `transacoes-db`

```mermaid
erDiagram
    CONTA ||--o{ TRANSACAO : possui
    CONTA {
        bigint id PK
        bigint usuario_id
        varchar nome
        varchar tipo
        bigint saldo_inicial_centavos
        timestamptz criada_em
    }
    TRANSACAO {
        bigint id PK
        bigint usuario_id
        bigint conta_id FK
        varchar descricao
        bigint valor_centavos
        varchar natureza
        varchar categoria
        date data
        timestamptz criada_em
    }
```

```sql
-- V1__init.sql (transacoes-service)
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
```

Saldo atual da conta (RN06), calculado na consulta e não armazenado:

```sql
SELECT c.saldo_inicial_centavos
     + COALESCE(SUM(CASE WHEN t.natureza = 'RECEITA' THEN t.valor_centavos
                         ELSE -t.valor_centavos END), 0) AS saldo_atual_centavos
FROM conta c
LEFT JOIN transacao t ON t.conta_id = c.id
WHERE c.id = :contaId
GROUP BY c.id;
```

---

## `alertas-db`

```mermaid
erDiagram
    ORCAMENTO {
        bigint id PK
        bigint usuario_id
        varchar categoria
        bigint limite_centavos
        timestamptz criado_em
    }
    GASTO_MENSAL {
        bigint usuario_id PK
        varchar categoria PK
        char ano_mes PK
        bigint total_centavos
        timestamptz atualizado_em
    }
    ALERTA {
        bigint id PK
        bigint usuario_id
        varchar tipo
        varchar categoria
        char ano_mes
        varchar mensagem
        bigint transacao_id
        boolean lido
        timestamptz criado_em
    }
    EVENTO_PROCESSADO {
        uuid event_id PK
        varchar tipo
        timestamptz processado_em
    }
```

As tabelas não têm FK entre si: orçamento, gasto e alerta se relacionam pela chave lógica (`usuario_id`, `categoria`, `ano_mes`).

```sql
-- V1__init.sql (alertas-service)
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
```

### Notas de implementação

- **Idempotência.** Inserir em `evento_processado` é o primeiro passo do processamento. Violação de PK significa evento repetido, que é ignorado. A inserção está na mesma transação do resto, então um rollback permite reprocessar o evento.
- **Atualização do gasto.** Com o consumidor em concorrência 1, ler e depois gravar dentro da transação é suficiente. Se a concorrência aumentar, usar `SELECT ... FOR UPDATE` na linha de `gasto_mensal`.
- **Enums como texto.** Nas entidades, use `@Enumerated(EnumType.STRING)`. Nunca use `ORDINAL`, que quebra se a ordem do enum mudar.
- **Dinheiro.** Use `long`/`Long` nas entidades e `BIGINT` no banco. Nunca use `double`/`float` para dinheiro.
