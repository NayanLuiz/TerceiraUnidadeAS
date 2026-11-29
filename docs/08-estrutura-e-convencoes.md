# 08 — Estrutura de pastas e convenções

## Estrutura do repositório

```
TerceiraUnidadePDM/
├── README.md
├── docker-compose.yml
├── .gitignore
├── docs/                                   # esta documentação + enunciado em PDF
├── infra/
│   └── rabbitmq/
│       ├── rabbitmq.conf                   # load_definitions = /etc/rabbitmq/definitions.json
│       └── definitions.json                # exchanges, filas, bindings, usuário
├── transacoes-service/
│   ├── Dockerfile
│   ├── pom.xml
│   ├── mvnw, .mvn/
│   ├── requests.http
│   └── src/
│       ├── main/
│       │   ├── java/br/ufrn/pdm/transacoes/
│       │   │   ├── TransacoesApplication.java
│       │   │   ├── controllers/            # TransacaoController, ContaController, ApiExceptionHandler
│       │   │   ├── services/               # TransacaoService, ContaService
│       │   │   ├── repositories/           # TransacaoRepository, ContaRepository, MovimentoConta (soma para o saldo)
│       │   │   ├── models/                 # Transacao, Conta, TipoConta, Natureza, Categoria
│       │   │   ├── dto/                    # NovaContaRequest, ContaResponse, NovaTransacaoRequest, TransacaoResponse, ErroCampo
│       │   │   ├── messaging/              # EventPublisher, RabbitEventPublisher, TransacaoEvent, TipoEvento
│       │   │   ├── exceptions/             # RecursoNaoEncontradoException, RegraNegocioException
│       │   │   └── config/                 # RabbitConfig, CorsConfig, ClockConfig
│       │   └── resources/
│       │       ├── application.yml
│       │       └── database/migration/     # V1__init.sql
│       └── test/java/br/ufrn/pdm/transacoes/
│           ├── services/                   # TransacaoServiceTest (com FakeEventPublisher), ContaServiceTest
│           ├── controllers/                # TransacaoControllerTest, ContaControllerTest (@WebMvcTest)
│           ├── messaging/                  # FakeEventPublisher, RabbitEventPublisherTest
│           └── config/                     # RabbitConfigTest (formato da mensagem)
├── alertas-service/
│   ├── Dockerfile
│   ├── pom.xml
│   ├── mvnw, .mvn/
│   ├── requests.http
│   └── src/
│       ├── main/
│       │   ├── java/br/ufrn/pdm/alertas/
│       │   │   ├── AlertasApplication.java
│       │   │   ├── controllers/            # OrcamentoController, AlertaController, ApiExceptionHandler
│       │   │   ├── services/               # OrcamentoService, AlertaService (processa eventos e aplica regras)
│       │   │   ├── repositories/           # OrcamentoRepository, AlertaRepository, GastoMensalRepository, EventoProcessadoRepository
│       │   │   ├── models/                 # Orcamento, Alerta, TipoAlerta, GastoMensal, GastoMensalId, EventoProcessado, Categoria, Natureza
│       │   │   ├── dto/                    # NovoOrcamentoRequest, AlterarOrcamentoRequest, OrcamentoResponse, AlertaResponse, ErroCampo
│       │   │   ├── rules/                  # RegraAlerta, ContextoAvaliacao, ProximoDoTetoRule, TetoEstouradoRule, GastoAltoRule, Moeda
│       │   │   ├── messaging/              # TransacaoEventListener, TransacaoEvent, TipoEvento
│       │   │   ├── exceptions/             # RecursoNaoEncontradoException, RegraNegocioException, ConflitoException
│       │   │   └── config/                 # RabbitConfig, CorsConfig, ClockConfig
│       │   └── resources/
│       │       ├── application.yml
│       │       └── database/migration/     # V1__init.sql
│       └── test/java/br/ufrn/pdm/alertas/
│           ├── rules/                      # um teste por regra, MoedaTest
│           ├── services/                   # AlertaServiceTest (idempotência, totais, regras aplicadas), OrcamentoServiceTest
│           ├── controllers/                # OrcamentoControllerTest, AlertaControllerTest (@WebMvcTest)
│           └── messaging/                  # TransacaoEventListenerTest (leitura do contrato, mensagens inválidas)
└── app-flutter/
    ├── pubspec.yaml
    └── lib/
        ├── main.dart
        ├── core/                           # config de URLs, formatação de moeda, tema
        ├── data/
        │   ├── services/                   # TransacoesApi, AlertasApi (package http)
        │   └── repositories/               # ContaRepository, TransacaoRepository, OrcamentoRepository, AlertaRepository
        ├── domain/models/                  # Conta, Transacao, Orcamento, Alerta
        └── ui/                             # MVVM: View + ViewModel por tela
            ├── contas/
            ├── transacoes/
            ├── orcamentos/
            ├── alertas/
            └── home/                       # navegação inferior
```

A estrutura atende ao item 6.1 do enunciado: cada microsserviço tem `models/`, `controllers/`, `services/`, `repositories/` e `database/`, com as mesmas pastas nos dois.

## Convenções de código (backend)

| Assunto | Convenção |
|---|---|
| Idioma | Domínio em português (`Transacao`, `Orcamento`, `valorCentavos`). Sufixos técnicos em inglês (`Controller`, `Service`, `Repository`). |
| Pacote base | `br.ufrn.pdm.transacoes` e `br.ufrn.pdm.alertas` |
| DTOs | `record` Java, com Bean Validation (`@NotBlank`, `@Positive`, `@PastOrPresent`, `@Size`) |
| Entidades | Classes JPA em `models/`, enums com `@Enumerated(EnumType.STRING)` |
| Injeção | Por construtor, campos `final`. Nunca `@Autowired` em campo. |
| Transações de banco | `@Transactional` em métodos de service. Exceção: query `@Modifying` do repository que precisa de commit antes de publicar evento (`TransacaoRepository.removerDoUsuario`). |
| Erros | Services lançam exceções de `exceptions/`. Um `@RestControllerAdvice` (`ApiExceptionHandler`) converte para `ProblemDetail`. |
| Usuário | `@RequestHeader("X-Usuario-Id") Long usuarioId` no controller, repassado ao service |
| Dinheiro | `long` em centavos, nunca `double` |
| Logs | SLF4J. Logar `eventId` ao publicar e consumir. |
| Configuração | `application.yml` com variáveis de ambiente para host, porta e senha, com valores padrão para rodar local |

## Convenções do app Flutter

Segue o mesmo padrão MVVM do `trabalho-pdm`: View + ViewModel por tela, repositories como fonte de dados e services HTTP. Cada API client trata `SocketException`/timeout e devolve um erro "serviço indisponível", que a View mostra no lugar do conteúdo (RF17).

## Git

| Assunto | Convenção |
|---|---|
| Repositório | Um único repositório (monorepo) com os dois serviços, a infra e o app |
| Branch principal | `main`, sempre funcionando com `docker compose up` |
| Branches | `feat/<assunto>`, `fix/<assunto>`, `docs/<assunto>` |
| Commits | Conventional Commits: `feat(transacoes): publica evento ao criar transação` |
| Pull requests | Revisados por outro integrante antes do merge |
| Não versionar | `target/`, `build/`, `.dart_tool/`, `.env`, `*.iml`, `.idea/` |
