package br.ufrn.pdm.transacoes.config;

import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.json.JsonMapper;

/**
 * O produtor declara só o exchange (docs/04). Fila, binding e DLQ vêm do
 * definitions.json do RabbitMQ e da declaração do alertas-service.
 */
@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "financas.events";

    @Bean
    TopicExchange financasEventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    /** Eventos em JSON, com o mesmo JsonMapper das respostas HTTP (datas em ISO-8601). */
    @Bean
    MessageConverter jsonMessageConverter(JsonMapper jsonMapper) {
        return new JacksonJsonMessageConverter(jsonMapper);
    }
}
