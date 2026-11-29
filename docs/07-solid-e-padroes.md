# 07 — SOLID e padrões de projeto

O enunciado exige **pelo menos 1 princípio SOLID** e **pelo menos 1 padrão de projeto**, ambos demonstráveis no código. O projeto aplica dois de cada. Se o tempo apertar, os obrigatórios são **DIP** e **Strategy**.

> Depois da implementação, preencha as colunas "Arquivo" com o caminho real e a linha, para mostrar na apresentação.

| Item | Tipo | Onde | Arquivo (preencher) |
|---|---|---|---|
| DIP — Dependency Inversion | SOLID | `TransacaoService` depende de `EventPublisher` | |
| OCP — Open/Closed | SOLID | `AlertaService` aceita novas `RegraAlerta` sem mudar | `alertas-service/.../services/AlertaService.java:36` (lista injetada) e `:103` (`avaliarRegras`) |
| Strategy | Padrão | Regras de alerta intercambiáveis | `alertas-service/.../rules/RegraAlerta.java:12` + `ProximoDoTetoRule`, `TetoEstouradoRule`, `GastoAltoRule` |
| Observer (publish/subscribe) | Padrão | Produtor e consumidor desacoplados pelo RabbitMQ | `alertas-service/.../messaging/TransacaoEventListener.java:35` (inscrição na fila) e `infra/rabbitmq/definitions.json` (binding `transacao.*`) |

---

## DIP — Dependency Inversion Principle (`transacoes-service`)

**Problema.** Se o `TransacaoService` usasse `RabbitTemplate` direto, a regra de negócio ficaria presa ao RabbitMQ. Testar o service exigiria um RabbitMQ rodando, e trocar para Kafka exigiria mexer no service.

**Solução.** O service depende de uma **abstração** (`EventPublisher`). A implementação concreta (`RabbitEventPublisher`) é injetada pelo Spring.

```java
// messaging/EventPublisher.java — abstração
public interface EventPublisher {
    void publicar(TransacaoEvent evento);
}
```

```java
// messaging/RabbitEventPublisher.java — detalhe de infraestrutura
@Component
public class RabbitEventPublisher implements EventPublisher {

    private static final String EXCHANGE = "financas.events";
    private final RabbitTemplate rabbitTemplate;

    public RabbitEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @Override
    public void publicar(TransacaoEvent evento) {
        String routingKey = switch (evento.tipo()) {
            case TRANSACAO_CRIADA -> "transacao.criada";
            case TRANSACAO_REMOVIDA -> "transacao.removida";
        };
        rabbitTemplate.convertAndSend(EXCHANGE, routingKey, evento);
    }
}
```

```java
// services/TransacaoService.java — regra de negócio
@Service
public class TransacaoService {

    private final TransacaoRepository transacaoRepository;
    private final ContaRepository contaRepository;
    private final EventPublisher eventPublisher;   // abstração, não RabbitTemplate

    public TransacaoService(TransacaoRepository transacaoRepository,
                            ContaRepository contaRepository,
                            EventPublisher eventPublisher) {
        this.transacaoRepository = transacaoRepository;
        this.contaRepository = contaRepository;
        this.eventPublisher = eventPublisher;
    }

    public Transacao criar(Long usuarioId, NovaTransacao dados) {
        // valida RN01–RN04, salva, depois publica
        ...
        eventPublisher.publicar(TransacaoEvent.criada(salva));
        return salva;
    }
}
```

**Como demonstrar.**

- No teste unitário, o service recebe um `FakeEventPublisher`, que guarda os eventos numa lista. O teste verifica que o evento foi publicado sem nenhum RabbitMQ rodando.
- Trocar para Kafka seria criar `KafkaEventPublisher implements EventPublisher`, sem tocar no `TransacaoService`.

---

## Strategy + OCP — regras de alerta (`alertas-service`)

**Problema.** Escrever as regras de alerta como uma sequência de `if` dentro do `AlertaService` faria cada regra nova exigir alteração nessa classe. Ela cresceria sem parar e ficaria difícil de testar.

**Solução.**

- Cada regra é uma **estratégia** que implementa a mesma interface.
- O `AlertaService` recebe a lista de todas as regras (o Spring injeta todos os beans que implementam `RegraAlerta`) e aplica uma por uma.
- Uma regra nova é **uma classe nova**: o service fica **fechado para modificação e aberto para extensão** (OCP).

```java
// rules/RegraAlerta.java — a estratégia
public interface RegraAlerta {
    Optional<Alerta> avaliar(ContextoAvaliacao ctx);
}
```

```java
// rules/ContextoAvaliacao.java — dados que toda regra recebe
public record ContextoAvaliacao(
        TransacaoEvent evento,
        Orcamento orcamento,
        long totalAntesCentavos,
        long totalDepoisCentavos) {
}
```

```java
// rules/ProximoDoTetoRule.java — RN12
@Component
public class ProximoDoTetoRule implements RegraAlerta {

    @Override
    public Optional<Alerta> avaliar(ContextoAvaliacao ctx) {
        long limite = ctx.orcamento().getLimiteCentavos();
        boolean antesAbaixoDe80 = ctx.totalAntesCentavos() * 100 < limite * 80;
        boolean depoisEntre80e100 = ctx.totalDepoisCentavos() * 100 >= limite * 80
                                 && ctx.totalDepoisCentavos() <= limite;
        if (antesAbaixoDe80 && depoisEntre80e100) {
            return Optional.of(Alerta.proximoDoTeto(ctx));
        }
        return Optional.empty();
    }
}
```

```java
// rules/TetoEstouradoRule.java — RN13
@Component
public class TetoEstouradoRule implements RegraAlerta {

    @Override
    public Optional<Alerta> avaliar(ContextoAvaliacao ctx) {
        long limite = ctx.orcamento().getLimiteCentavos();
        if (ctx.totalAntesCentavos() <= limite && ctx.totalDepoisCentavos() > limite) {
            return Optional.of(Alerta.tetoEstourado(ctx));
        }
        return Optional.empty();
    }
}
```

```java
// rules/GastoAltoRule.java — RN14
@Component
public class GastoAltoRule implements RegraAlerta {

    @Override
    public Optional<Alerta> avaliar(ContextoAvaliacao ctx) {
        long limite = ctx.orcamento().getLimiteCentavos();
        if (ctx.evento().valorCentavos() * 100 >= limite * 30) {
            return Optional.of(Alerta.gastoAlto(ctx));
        }
        return Optional.empty();
    }
}
```

```java
// services/AlertaService.java — o contexto que usa as estratégias
@Service
public class AlertaService {

    private final List<RegraAlerta> regras;   // Spring injeta TODAS as implementações
    private final AlertaRepository alertaRepository;
    ...

    void avaliarRegras(ContextoAvaliacao ctx) {
        regras.stream()
              .map(regra -> regra.avaliar(ctx))
              .flatMap(Optional::stream)
              .forEach(alertaRepository::save);
    }
}
```

Multiplicações em `long` (`total * 100 < limite * 80`) evitam erro de arredondamento com porcentagem em ponto flutuante.

**Como demonstrar.**

- Mostre que criar uma regra nova, como `GastoNoFimDeSemanaRule`, é adicionar um arquivo com `@Component`, sem nenhuma linha alterada no `AlertaService`.
- Mostre também que cada regra tem seu próprio teste unitário, sem banco.

---

## Observer (publish/subscribe) — comunicação entre serviços

O `transacoes-service` é o **sujeito**: publica "algo aconteceu" sem saber quem escuta. O `alertas-service` é um **observador** inscrito pela fila `alertas.transacoes`.

- Um novo observador (por exemplo, um serviço de relatórios) se inscreve criando outra fila ligada ao exchange `financas.events`.
- Nem o produtor nem o consumidor atual mudam.

É o Observer aplicado entre processos, com o RabbitMQ como intermediário. Veja [04](04-comunicacao-eventos.md).

---

## SRP — bônus

Não é preciso apresentar, mas a divisão em camadas já segue o SRP:

- controller só traduz HTTP;
- service só aplica regra;
- repository só acessa dados;
- cada `RegraAlerta` cuida de uma única regra;
- `RabbitEventPublisher` só publica.
