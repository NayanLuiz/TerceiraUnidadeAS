package br.ufrn.pdm.alertas.config;

import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.FanoutExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Topologia do consumidor (docs/04). O RabbitMQ já a cria pelo infra/rabbitmq/definitions.json;
 * declarar aqui de novo é idempotente e permite rodar contra um broker vazio.
 * Os argumentos precisam ser IDÊNTICOS aos do definitions.json, senão o broker responde PRECONDITION_FAILED.
 * Retry (3 tentativas) e o reject sem requeue que manda para a DLQ estão no application.yml.
 */
@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "financas.events";
    public static final String FILA = "alertas.transacoes";
    public static final String ROUTING_KEY = "transacao.*";
    public static final String DLX = "financas.dlx";
    public static final String DLQ = "alertas.transacoes.dlq";

    @Bean
    TopicExchange financasEventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    @Bean
    FanoutExchange financasDlx() {
        return new FanoutExchange(DLX, true, false);
    }

    @Bean
    Queue alertasTransacoesQueue() {
        return QueueBuilder.durable(FILA)
                .deadLetterExchange(DLX)
                .withArgument("x-queue-type", "classic")
                .build();
    }

    @Bean
    Queue alertasTransacoesDlq() {
        return QueueBuilder.durable(DLQ)
                .withArgument("x-queue-type", "classic")
                .build();
    }

    @Bean
    Binding alertasTransacoesBinding() {
        return BindingBuilder.bind(alertasTransacoesQueue()).to(financasEventsExchange()).with(ROUTING_KEY);
    }

    @Bean
    Binding dlqBinding() {
        return BindingBuilder.bind(alertasTransacoesDlq()).to(financasDlx());
    }
}
