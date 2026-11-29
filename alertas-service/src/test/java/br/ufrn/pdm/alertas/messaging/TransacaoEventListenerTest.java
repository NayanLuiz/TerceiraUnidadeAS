package br.ufrn.pdm.alertas.messaging;

import br.ufrn.pdm.alertas.models.Categoria;
import br.ufrn.pdm.alertas.models.Natureza;
import br.ufrn.pdm.alertas.services.AlertaService;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.AmqpRejectAndDontRequeueException;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class TransacaoEventListenerTest {

    /** JSON de exemplo do docs/04, com um campo extra que o consumidor deve ignorar. */
    private static final String EXEMPLO = """
            {
              "eventId": "7f1c2a4e-9b0d-4c55-8a51-2f0e6d3b9c11",
              "tipo": "TRANSACAO_CRIADA",
              "versao": 1,
              "ocorridoEm": "2026-11-28T14:03:12Z",
              "transacaoId": 42,
              "usuarioId": 1,
              "descricao": "Supermercado",
              "categoria": "ALIMENTACAO",
              "natureza": "DESPESA",
              "valorCentavos": 29000,
              "data": "2026-11-28",
              "campoNovo": "ignorado"
            }
            """;

    private final AlertaService service = mock(AlertaService.class);
    private final TransacaoEventListener listener = new TransacaoEventListener(service, JsonMapper.builder().build());

    @Test
    void leOContratoSemContentType() {
        // Mensagem publicada pelo painel do RabbitMQ: sem content_type e sem __TypeId__.
        listener.receber(new Message(EXEMPLO.getBytes(StandardCharsets.UTF_8), new MessageProperties()));

        verify(service).processar(any());
        TransacaoEvent e = listener.ler(EXEMPLO.getBytes(StandardCharsets.UTF_8));
        assertThat(e.eventId()).isEqualTo(UUID.fromString("7f1c2a4e-9b0d-4c55-8a51-2f0e6d3b9c11"));
        assertThat(e.categoria()).isEqualTo(Categoria.ALIMENTACAO);
        assertThat(e.natureza()).isEqualTo(Natureza.DESPESA);
        assertThat(e.valorCentavos()).isEqualTo(29000);
        assertThat(e.data()).isEqualTo(LocalDate.of(2026, 11, 28));
    }

    @Test
    void jsonQuebradoVaiParaADlq() {   // CT18
        assertThatThrownBy(() -> listener.receber(new Message("{quebrado".getBytes(), new MessageProperties())))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
        verify(service, never()).processar(any());
    }

    @Test
    void eventoSemCampoObrigatorioVaiParaADlq() {
        String semEventId = EXEMPLO.replace("\"eventId\": \"7f1c2a4e-9b0d-4c55-8a51-2f0e6d3b9c11\",", "");

        assertThatThrownBy(() -> listener.ler(semEventId.getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class)
                .hasMessageContaining("eventId");
    }

    @Test
    void versaoDesconhecidaVaiParaADlq() {
        String v2 = EXEMPLO.replace("\"versao\": 1", "\"versao\": 2");

        assertThatThrownBy(() -> listener.ler(v2.getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class)
                .hasMessageContaining("versao");
    }

    @Test
    void categoriaForaDoEnumVaiParaADlq() {
        String errada = EXEMPLO.replace("ALIMENTACAO", "MERCADO");

        assertThatThrownBy(() -> listener.ler(errada.getBytes(StandardCharsets.UTF_8)))
                .isInstanceOf(AmqpRejectAndDontRequeueException.class);
    }
}
