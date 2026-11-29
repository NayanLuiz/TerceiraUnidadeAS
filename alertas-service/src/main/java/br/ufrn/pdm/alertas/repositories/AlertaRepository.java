package br.ufrn.pdm.alertas.repositories;

import br.ufrn.pdm.alertas.models.Alerta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AlertaRepository extends JpaRepository<Alerta, Long> {

    /** Mais recentes primeiro. O id desempata alertas da mesma despesa, criados no mesmo instante. */
    List<Alerta> findByUsuarioIdOrderByCriadoEmDescIdDesc(Long usuarioId);

    List<Alerta> findByUsuarioIdAndLidoFalseOrderByCriadoEmDescIdDesc(Long usuarioId);

    Optional<Alerta> findByIdAndUsuarioId(Long id, Long usuarioId);
}
