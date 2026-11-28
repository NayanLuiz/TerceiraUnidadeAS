package br.ufrn.pdm.transacoes.messaging;

/**
 * Abstração da publicação de eventos (DIP, docs/07).
 * O TransacaoService depende desta interface, não do RabbitMQ.
 * Nos testes entra um FakeEventPublisher; em produção, o RabbitEventPublisher.
 */
public interface EventPublisher {

    /** Publica o evento. Não lança exceção: falhas ficam no log (limitação em docs/03). */
    void publicar(TransacaoEvent evento);
}
