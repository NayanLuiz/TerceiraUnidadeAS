package br.ufrn.pdm.alertas.rules;

import br.ufrn.pdm.alertas.messaging.TipoEvento;
import br.ufrn.pdm.alertas.messaging.TransacaoEvent;
import br.ufrn.pdm.alertas.models.Categoria;
import br.ufrn.pdm.alertas.models.Natureza;
import br.ufrn.pdm.alertas.models.Orcamento;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/** Monta contextos de avaliação para os testes das regras. Limite padrão: R$ 1.000,00. */
final class Contextos {

    static final long LIMITE = 100_000;

    private Contextos() {
    }

    /** Despesa de {@code valor} que leva o gasto de {@code antes} para {@code antes + valor}. */
    static ContextoAvaliacao despesa(long antes, long valor) {
        return despesa(antes, valor, LIMITE);
    }

    static ContextoAvaliacao despesa(long antes, long valor, long limite) {
        TransacaoEvent evento = new TransacaoEvent(UUID.randomUUID(), TipoEvento.TRANSACAO_CRIADA, 1,
                Instant.EPOCH, 42L, 1L, "Supermercado", Categoria.ALIMENTACAO, Natureza.DESPESA,
                valor, LocalDate.of(2026, 11, 28));
        Orcamento orcamento = new Orcamento(1L, Categoria.ALIMENTACAO, limite, Instant.EPOCH);
        return new ContextoAvaliacao(evento, orcamento, antes, antes + valor, Instant.EPOCH);
    }
}
