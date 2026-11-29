package br.ufrn.pdm.alertas.models;

import jakarta.persistence.Column;
import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Read model local: total de despesas de (usuário, categoria, mês), mantido a partir dos eventos (RF12).
 * Existe mesmo sem orçamento na categoria (RN10).
 */
@Entity
@Table(name = "gasto_mensal")
public class GastoMensal {

    @EmbeddedId
    private GastoMensalId id;

    @Column(name = "total_centavos", nullable = false)
    private long totalCentavos;

    @Column(name = "atualizado_em", nullable = false)
    private Instant atualizadoEm;

    protected GastoMensal() {
        // exigido pelo JPA
    }

    /** Gasto ainda sem nenhuma despesa. */
    public GastoMensal(GastoMensalId id, Instant agora) {
        this.id = id;
        this.totalCentavos = 0;
        this.atualizadoEm = agora;
    }

    public GastoMensalId getId() {
        return id;
    }

    public long getTotalCentavos() {
        return totalCentavos;
    }

    public void atualizarTotal(long totalCentavos, Instant agora) {
        this.totalCentavos = totalCentavos;
        this.atualizadoEm = agora;
    }

    public Instant getAtualizadoEm() {
        return atualizadoEm;
    }
}
