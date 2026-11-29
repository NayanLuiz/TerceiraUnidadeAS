package br.ufrn.pdm.alertas.rules;

import br.ufrn.pdm.alertas.messaging.TransacaoEvent;
import br.ufrn.pdm.alertas.models.Alerta;
import br.ufrn.pdm.alertas.models.Orcamento;
import br.ufrn.pdm.alertas.models.TipoAlerta;

import java.time.Instant;

/**
 * Dados que toda regra recebe: a despesa, o orçamento da categoria e o gasto do mês antes e depois dela.
 * {@code agora} é o instante de criação dos alertas.
 */
public record ContextoAvaliacao(
        TransacaoEvent evento,
        Orcamento orcamento,
        long totalAntesCentavos,
        long totalDepoisCentavos,
        Instant agora) {

    public long limiteCentavos() {
        return orcamento.getLimiteCentavos();
    }

    /** Monta o alerta desta despesa. As regras só escolhem o tipo e a mensagem. */
    public Alerta alerta(TipoAlerta tipo, String mensagem) {
        return new Alerta(evento.usuarioId(), tipo, evento.categoria(), evento.anoMes(),
                mensagem, evento.transacaoId(), agora);
    }
}
