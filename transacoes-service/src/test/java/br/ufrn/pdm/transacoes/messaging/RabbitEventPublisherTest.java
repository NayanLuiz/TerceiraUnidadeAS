package br.ufrn.pdm.transacoes.messaging;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

import br.ufrn.pdm.transacoes.models.Categoria;
import br.ufrn.pdm.transacoes.models.Natureza;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpConnectException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.core.task.SyncTaskExecutor;
import org.springframework.core.task.TaskExecutor;
import org.springframework.core.task.TaskRejectedException;

class RabbitEventPublisherTest {

    private final RabbitTemplate rabbitTemplate = mock(RabbitTemplate.class);

    @Test
    void enviaAoExchangeComARoutingKeyDoTipo() {
        // SyncTaskExecutor roda na própria thread do teste, sem esperar.
        new RabbitEventPublisher(rabbitTemplate, new SyncTaskExecutor()).publicar(evento(TipoEvento.TRANSACAO_REMOVIDA));

        verify(rabbitTemplate).convertAndSend("financas.events", "transacao.removida", evento(TipoEvento.TRANSACAO_REMOVIDA));
    }

    @Test
    void rabbitForaNaoPropagaErro() {
        doThrow(new AmqpConnectException(new java.net.ConnectException("Connection refused")))
                .when(rabbitTemplate).convertAndSend(anyString(), anyString(), any(Object.class));

        assertThatCode(() -> new RabbitEventPublisher(rabbitTemplate, new SyncTaskExecutor())
                .publicar(evento(TipoEvento.TRANSACAO_CRIADA))).doesNotThrowAnyException();
    }

    @Test
    void filaDeEnvioCheiaNaoPropagaErro() {
        TaskExecutor cheio = tarefa -> {
            throw new TaskRejectedException("fila cheia");
        };

        assertThatCode(() -> new RabbitEventPublisher(rabbitTemplate, cheio)
                .publicar(evento(TipoEvento.TRANSACAO_CRIADA))).doesNotThrowAnyException();
        verify(rabbitTemplate, never()).convertAndSend(anyString(), anyString(), any(Object.class));
    }

    private static TransacaoEvent evento(TipoEvento tipo) {
        return new TransacaoEvent(UUID.fromString("3f2c8a1e-9b7d-4c1a-8e2f-5a6b7c8d9e0f"), tipo, 1,
                Instant.parse("2026-11-28T17:00:00Z"), 42L, 1L, "Supermercado",
                Categoria.ALIMENTACAO, Natureza.DESPESA, 29000, LocalDate.of(2026, 11, 28));
    }
}
