# 09 — Infraestrutura e execução

## Containers

| Container | Imagem | Porta no host | Uso |
|---|---|---|---|
| `rabbitmq` | `rabbitmq:4-management` | 5672 (AMQP), 15672 (painel) | Mensageria |
| `transacoes-db` | `postgres:17` | 5433 | Banco do `transacoes-service` |
| `alertas-db` | `postgres:17` | 5434 | Banco do `alertas-service` |
| `transacoes-service` | build de `./transacoes-service` | 8081 | API de contas e transações |
| `alertas-service` | build de `./alertas-service` | 8082 | API de orçamentos e alertas |

Painel do RabbitMQ: http://localhost:15672 (usuário `financas`, senha `financas`). Credenciais servem só para desenvolvimento local.

## `docker-compose.yml` (esboço)

```yaml
services:
  rabbitmq:
    image: rabbitmq:4-management
    ports: ["5672:5672", "15672:15672"]
    volumes:
      - ./infra/rabbitmq/rabbitmq.conf:/etc/rabbitmq/rabbitmq.conf:ro
      - ./infra/rabbitmq/definitions.json:/etc/rabbitmq/definitions.json:ro
      - rabbitmq-data:/var/lib/rabbitmq
    healthcheck:
      test: ["CMD", "rabbitmq-diagnostics", "-q", "ping"]
      interval: 10s
      timeout: 5s
      retries: 6

  transacoes-db:
    image: postgres:17
    environment:
      POSTGRES_DB: transacoes
      POSTGRES_USER: transacoes
      POSTGRES_PASSWORD: transacoes
    ports: ["5433:5432"]
    volumes: [transacoes-data:/var/lib/postgresql/data]
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U transacoes -d transacoes"]
      interval: 5s
      retries: 10

  alertas-db:
    image: postgres:17
    environment:
      POSTGRES_DB: alertas
      POSTGRES_USER: alertas
      POSTGRES_PASSWORD: alertas
    ports: ["5434:5432"]
    volumes: [alertas-data:/var/lib/postgresql/data]
    healthcheck:
      test: ["CMD-SHELL", "pg_isready -U alertas -d alertas"]
      interval: 5s
      retries: 10

  transacoes-service:
    build: ./transacoes-service
    ports: ["8081:8081"]
    environment:
      DB_URL: jdbc:postgresql://transacoes-db:5432/transacoes
      DB_USER: transacoes
      DB_PASSWORD: transacoes
      RABBITMQ_HOST: rabbitmq
    depends_on:
      transacoes-db: { condition: service_healthy }
      rabbitmq: { condition: service_healthy }

  alertas-service:
    build: ./alertas-service
    ports: ["8082:8082"]
    environment:
      DB_URL: jdbc:postgresql://alertas-db:5432/alertas
      DB_USER: alertas
      DB_PASSWORD: alertas
      RABBITMQ_HOST: rabbitmq
    depends_on:
      alertas-db: { condition: service_healthy }
      rabbitmq: { condition: service_healthy }

volumes:
  rabbitmq-data:
  transacoes-data:
  alertas-data:
```

Pontos importantes:

- Os dois serviços **não** dependem um do outro no `depends_on`. Isso é a independência exigida pelo enunciado.
- `postgres:17` usa `/var/lib/postgresql/data` como diretório de dados. A partir da imagem 18 o caminho mudou, então mantenha a versão 17 ou ajuste o volume.

## `infra/rabbitmq/rabbitmq.conf`

```ini
load_definitions = /etc/rabbitmq/definitions.json
```

Quando o RabbitMQ carrega um arquivo de definições na inicialização, ele **não** cria o usuário padrão `guest`. Por isso o `definitions.json` precisa conter o usuário `financas`, o vhost `/` e as permissões, além de exchanges, filas e bindings ([04](04-comunicacao-eventos.md#topologia-do-rabbitmq)).

Para gerar o arquivo no formato certo:

1. Rode `docker run --rm -p 15672:15672 -p 5672:5672 rabbitmq:4-management`.
2. No painel (login `guest`/`guest`), crie o usuário `financas` com tag `administrator` e permissões no vhost `/`.
3. Crie os exchanges, as filas (com o argumento `x-dead-letter-exchange` em `alertas.transacoes`) e os bindings.
4. Exporte em *Overview → Export definitions* e salve em `infra/rabbitmq/definitions.json`.

## `application.yml` (esboço — `transacoes-service`)

```yaml
server:
  port: 8081

spring:
  application:
    name: transacoes-service
  datasource:
    url: ${DB_URL:jdbc:postgresql://localhost:5433/transacoes}
    username: ${DB_USER:transacoes}
    password: ${DB_PASSWORD:transacoes}
  jpa:
    hibernate:
      ddl-auto: validate
    open-in-view: false
  flyway:
    locations: classpath:database/migration
  rabbitmq:
    host: ${RABBITMQ_HOST:localhost}
    port: 5672
    username: ${RABBITMQ_USER:financas}
    password: ${RABBITMQ_PASSWORD:financas}

management:
  endpoints:
    web:
      exposure:
        include: health
```

O `alertas-service` é igual, com estas diferenças:

- porta `8082`;
- banco padrão `localhost:5434/alertas`;
- bloco `spring.rabbitmq.listener.simple` de retry ([04](04-comunicacao-eventos.md#retry-e-dlq)).

## `Dockerfile` (igual nos dois serviços, mudando a porta)

```dockerfile
FROM eclipse-temurin:21-jdk AS build
WORKDIR /app
COPY . .
RUN ./mvnw -q -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8081
ENTRYPOINT ["java", "-jar", "app.jar"]
```

## Como rodar

**Tudo em containers** (para a demonstração):

```bash
docker compose up -d --build
docker compose ps                      # todos "healthy"/"running"
curl localhost:8081/actuator/health
curl localhost:8082/actuator/health
./infra/ct-transacoes.sh               # CT01–CT06 do transacoes-service (precisa de curl e jq)
./infra/ct-alertas.sh                  # CT05, CT07–CT18, CT21, CT22 do alertas-service (curl e jq)
```

**Só a infra em container, serviços pela IDE** (durante o desenvolvimento):

```bash
docker compose up -d rabbitmq transacoes-db alertas-db
cd transacoes-service && ./mvnw spring-boot:run
cd alertas-service && ./mvnw spring-boot:run
```

**Comandos da demo de resiliência:**

```bash
docker compose stop alertas-service    # derruba alertas
docker compose start alertas-service   # religa
docker compose logs -f alertas-service # acompanha o processamento do acúmulo
```

**Zerar tudo** (apaga os bancos e as mensagens):

```bash
docker compose down -v
```

## App Flutter

As URLs dos serviços vêm de `--dart-define`:

```bash
flutter run \
  --dart-define=TRANSACOES_URL=http://10.0.2.2:8081 \
  --dart-define=ALERTAS_URL=http://10.0.2.2:8082
```

| Onde o app roda | Host a usar |
|---|---|
| Emulador Android | `10.0.2.2` |
| Flutter Web / desktop | `localhost` |
| Celular físico na mesma rede | IP da máquina, por exemplo `192.168.0.10` |

No Flutter Web, os serviços precisam liberar CORS para a origem do app (RNF11), configurado no `CorsConfig` de cada serviço.
