package br.ufrn.pdm.alertas.messaging;

import br.ufrn.pdm.alertas.config.RabbitConfig;
import br.ufrn.pdm.alertas.services.AlertaService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

/**
 * Observador da fila alertas.transacoes (docs/04, "como o outro serviço responde").
 * Lê o JSON pelo contrato, sem depender de content-type nem do header __TypeId__: assim também
 * aceita mensagens publicadas à mão pelo painel do RabbitMQ (CT17).
 *
 * Ack automático ao terminar sem exceção. Com exceção, o Spring AMQP retenta (3 tentativas,
 * application.yml) e depois rejeita sem requeue: o RabbitMQ manda para financas.dlx → alertas.transacoes.dlq.
 */
@Component
public class TransacaoEventListener {

    private static final Logger log = LoggerFactory.getLogger(TransacaoEventListener.class);

    private final AlertaService alertaService;
    private final JsonMapper jsonMapper;

    public TransacaoEventListener(AlertaService alertaService, JsonMapper jsonMapper) {
        this.alertaService = alertaService;
        this.jsonMapper = jsonMapper;
    }

    @RabbitListener(queues = RabbitConfig.FILA)
    public void receber(Message mensagem) {
        TransacaoEvent evento = ler(mensagem.getBody());
        log.info("Evento recebido eventId={} tipo={} transacaoId={}",
                evento.eventId(), evento.tipo(), evento.transacaoId());
        alertaService.processar(evento);
    }

    /** Mensagem fora do contrato não vai melhorar com retry, mas segue o mesmo caminho até a DLQ (CT18). */
    TransacaoEvent ler(byte[] corpo) {
        TransacaoEvent evento;
        try {
            evento = jsonMapper.readValue(corpo, TransacaoEvent.class);
        } catch (JacksonException e) {
            log.warn("Mensagem inválida, JSON ilegível: {}", e.getOriginalMessage());
            throw new AmqpRejectAndDontRequeueException("JSON ilegível", e);
        }
        String problema = evento == null ? "corpo vazio" : evento.problema();
        if (problema != null) {
            log.warn("Mensagem inválida, {} eventId={}", problema, evento == null ? null : evento.eventId());
            throw new AmqpRejectAndDontRequeueException("Evento fora do contrato: " + problema);
        }
        return evento;
    }
}
