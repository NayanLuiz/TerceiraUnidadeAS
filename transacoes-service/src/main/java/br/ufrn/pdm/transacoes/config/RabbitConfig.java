package br.ufrn.pdm.transacoes.config;

import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.support.converter.ClassMapper;
import org.springframework.amqp.support.converter.JacksonJsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import tools.jackson.databind.json.JsonMapper;

/**
 * O produtor declara só o exchange (docs/04). Fila, binding e DLQ vêm do
 * definitions.json do RabbitMQ e da declaração do alertas-service.
 */
@Configuration
public class RabbitConfig {

    public static final String EXCHANGE = "financas.events";
    public static final String EXECUTOR_EVENTOS = "eventosExecutor";

    @Bean
    TopicExchange financasEventsExchange() {
        return new TopicExchange(EXCHANGE, true, false);
    }

    /**
     * Eventos em JSON, com o mesmo JsonMapper das respostas HTTP (datas em ISO-8601).
     * Sem o header __TypeId__: ele levaria o nome da classe Java deste serviço, que o
     * alertas-service não tem. O contrato entre os dois é só o JSON (docs/03).
     */
    @Bean
    MessageConverter jsonMessageConverter(JsonMapper jsonMapper) {
        JacksonJsonMessageConverter converter = new JacksonJsonMessageConverter(jsonMapper);
        converter.setClassMapper(new SemTipoNoHeader());
        return converter;
    }

    /**
     * Uma única thread envia os eventos, então eles saem na ordem em que foram gerados.
     * O POST não espera o RabbitMQ: com o broker fora, quem fica esperando é esta thread.
     * No desligamento, espera até 10 s para enviar o que ainda está na fila.
     */
    @Bean(EXECUTOR_EVENTOS)
    ThreadPoolTaskExecutor eventosExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(1000);
        executor.setThreadNamePrefix("eventos-");
        executor.setWaitForTasksToCompleteOnShutdown(true);
        executor.setAwaitTerminationSeconds(10);
        return executor;
    }

    /** Este serviço só publica: não escreve o tipo no header e não converte mensagens recebidas. */
    static final class SemTipoNoHeader implements ClassMapper {

        @Override
        public void fromClass(Class<?> clazz, MessageProperties properties) {
            // de propósito, nada no header
        }

        @Override
        public Class<?> toClass(MessageProperties properties) {
            throw new UnsupportedOperationException("transacoes-service não consome mensagens");
        }
    }
}
