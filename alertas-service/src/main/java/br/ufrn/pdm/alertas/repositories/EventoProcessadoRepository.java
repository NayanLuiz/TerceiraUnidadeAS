package br.ufrn.pdm.alertas.repositories;

import br.ufrn.pdm.alertas.models.EventoProcessado;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.UUID;

public interface EventoProcessadoRepository extends JpaRepository<EventoProcessado, UUID> {

    /**
     * Registra o evento como processado (RN18). Devolve 1 se é a primeira vez e 0 se o eventId já existia.
     * ON CONFLICT evita a exceção de PK, que marcaria a transação inteira para rollback.
     * Roda dentro da transação do AlertaService: se o processamento falhar, o registro também é desfeito.
     */
    @Modifying
    @Query(value = """
            INSERT INTO evento_processado (event_id, tipo, processado_em)
            VALUES (:eventId, :tipo, now())
            ON CONFLICT (event_id) DO NOTHING
            """, nativeQuery = true)
    int registrar(@Param("eventId") UUID eventId, @Param("tipo") String tipo);
}
