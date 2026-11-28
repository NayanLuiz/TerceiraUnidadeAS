package br.ufrn.pdm.transacoes.messaging;

import br.ufrn.pdm.transacoes.config.RabbitConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/** Implementação RabbitMQ do EventPublisher: envia ao exchange financas.events. */
@Component
public class RabbitEventPublisher implements EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(RabbitEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;

    public RabbitEventPublisher(RabbitTemplate rabbitTemplate) {
        this.rabbitTemplate = rabbitTemplate;
    }

    @Override
    public void publicar(TransacaoEvent evento) {
        try {
            // JSON e mensagem persistente (padrão do RabbitTemplate), ver RabbitConfig.
            rabbitTemplate.convertAndSend(RabbitConfig.EXCHANGE, evento.tipo().routingKey(), evento);
            log.info("Evento publicado eventId={} tipo={} transacaoId={}",
                    evento.eventId(), evento.tipo(), evento.transacaoId());
        } catch (AmqpException e) {
            // A transação já foi salva: a resposta HTTP continua de sucesso e o evento se perde.
            // Melhoria possível: Transactional Outbox (docs/03, limitações conhecidas).
            log.error("Falha ao publicar evento eventId={} tipo={} transacaoId={}: {}",
                    evento.eventId(), evento.tipo(), evento.transacaoId(), e.getMessage());
        }
    }
}
