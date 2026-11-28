package br.ufrn.pdm.transacoes.messaging;

import br.ufrn.pdm.transacoes.models.Categoria;
import br.ufrn.pdm.transacoes.models.Natureza;
import br.ufrn.pdm.transacoes.models.Transacao;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * Contrato do evento, versão 1 (docs/04-comunicacao-eventos.md).
 * O alertas-service tem a sua própria cópia desta classe: mudar um campo aqui exige mudar lá.
 */
public record TransacaoEvent(
        UUID eventId,
        TipoEvento tipo,
        int versao,
        Instant ocorridoEm,
        Long transacaoId,
        Long usuarioId,
        String descricao,
        Categoria categoria,
        Natureza natureza,
        long valorCentavos,
        LocalDate data) {

    public static final int VERSAO_ATUAL = 1;

    public static TransacaoEvent criada(Transacao t, Instant agora) {
        return de(TipoEvento.TRANSACAO_CRIADA, t, agora);
    }

    /** Leva os valores da transação removida, para o consumidor saber quanto subtrair. */
    public static TransacaoEvent removida(Transacao t, Instant agora) {
        return de(TipoEvento.TRANSACAO_REMOVIDA, t, agora);
    }

    private static TransacaoEvent de(TipoEvento tipo, Transacao t, Instant agora) {
        return new TransacaoEvent(
                UUID.randomUUID(),
                tipo,
                VERSAO_ATUAL,
                agora,
                t.getId(),
                t.getUsuarioId(),
                t.getDescricao(),
                t.getCategoria(),
                t.getNatureza(),
                t.getValorCentavos(),
                t.getData());
    }
}
