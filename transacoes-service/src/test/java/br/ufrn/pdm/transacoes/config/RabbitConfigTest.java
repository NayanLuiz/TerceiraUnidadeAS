package br.ufrn.pdm.transacoes.config;

import static org.assertj.core.api.Assertions.assertThat;

import br.ufrn.pdm.transacoes.messaging.TipoEvento;
import br.ufrn.pdm.transacoes.messaging.TransacaoEvent;
import br.ufrn.pdm.transacoes.models.Categoria;
import br.ufrn.pdm.transacoes.models.Natureza;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import tools.jackson.databind.json.JsonMapper;

/** Formato da mensagem que vai para o RabbitMQ (contrato em docs/03). */
class RabbitConfigTest {

    private final RabbitConfig config = new RabbitConfig();

    @Test
    void mensagemEhJsonSemHeaderComONomeDaClasseJava() {
        TransacaoEvent evento = new TransacaoEvent(
                UUID.fromString("3f2c8a1e-9b7d-4c1a-8e2f-5a6b7c8d9e0f"), TipoEvento.TRANSACAO_CRIADA, 1,
                Instant.parse("2026-11-28T17:00:00Z"), 42L, 1L, "Supermercado",
                Categoria.ALIMENTACAO, Natureza.DESPESA, 29000, LocalDate.of(2026, 11, 28));

        Message msg = config.jsonMessageConverter(JsonMapper.builder().build())
                .toMessage(evento, new MessageProperties());

        assertThat(msg.getMessageProperties().getHeaders()).doesNotContainKey("__TypeId__");
        assertThat(msg.getMessageProperties().getContentType()).isEqualTo(MessageProperties.CONTENT_TYPE_JSON);
        String json = new String(msg.getBody(), StandardCharsets.UTF_8);
        assertThat(json)
                .contains("\"tipo\":\"TRANSACAO_CRIADA\"")
                .contains("\"ocorridoEm\":\"2026-11-28T17:00:00Z\"")
                .contains("\"data\":\"2026-11-28\"")
                .contains("\"valorCentavos\":29000");
    }
}
