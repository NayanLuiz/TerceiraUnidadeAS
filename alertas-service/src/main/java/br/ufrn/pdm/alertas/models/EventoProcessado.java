package br.ufrn.pdm.alertas.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * Registro de idempotência (RN18): um eventId só é processado uma vez.
 * A gravação é feita por EventoProcessadoRepository.registrar (INSERT ... ON CONFLICT DO NOTHING);
 * a entidade existe para o mapeamento e o ddl-auto=validate.
 */
@Entity
@Table(name = "evento_processado")
public class EventoProcessado {

    @Id
    @Column(name = "event_id", nullable = false)
    private UUID eventId;

    @Column(nullable = false, length = 30)
    private String tipo;

    @Column(name = "processado_em", nullable = false)
    private Instant processadoEm;

    protected EventoProcessado() {
        // exigido pelo JPA
    }

    public UUID getEventId() {
        return eventId;
    }

    public String getTipo() {
        return tipo;
    }

    public Instant getProcessadoEm() {
        return processadoEm;
    }
}
