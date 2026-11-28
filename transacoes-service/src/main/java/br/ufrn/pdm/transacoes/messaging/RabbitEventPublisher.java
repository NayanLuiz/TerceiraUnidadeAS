package br.ufrn.pdm.transacoes.messaging;

import br.ufrn.pdm.transacoes.config.RabbitConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.stereotype.Component;

/**
 * Implementação RabbitMQ do EventPublisher: envia ao exchange financas.events.
 * O envio roda no executor de eventos (RabbitConfig), fora da thread da requisição HTTP.
 */
@Component
public class RabbitEventPublisher implements EventPublisher {

    private static final Logger log = LoggerFactory.getLogger(RabbitEventPublisher.class);

    private final RabbitTemplate rabbitTemplate;
    private final TaskExecutor executor;

    public RabbitEventPublisher(RabbitTemplate rabbitTemplate,
                                @Qualifier(RabbitConfig.EXECUTOR_EVENTOS) TaskExecutor executor) {
        this.rabbitTemplate = rabbitTemplate;
        this.executor = executor;
    }

    @Override
    public void publicar(TransacaoEvent evento) {
        try {
            executor.execute(() -> enviar(evento));
        } catch (TaskRejectedException e) {
            // Fila do executor cheia (RabbitMQ fora há muito tempo) ou serviço desligando.
            log.error("Evento descartado, fila de envio cheia eventId={} tipo={} transacaoId={}",
                    evento.eventId(), evento.tipo(), evento.transacaoId());
        }
    }

    private void enviar(TransacaoEvent evento) {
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
