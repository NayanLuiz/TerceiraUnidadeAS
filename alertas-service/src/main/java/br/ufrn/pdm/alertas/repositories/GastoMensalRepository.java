package br.ufrn.pdm.alertas.repositories;

import br.ufrn.pdm.alertas.models.GastoMensal;
import br.ufrn.pdm.alertas.models.GastoMensalId;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface GastoMensalRepository extends JpaRepository<GastoMensal, GastoMensalId> {

    /** Gastos de todas as categorias do usuário num mês ('AAAA-MM'), para GET /orcamentos. */
    List<GastoMensal> findByIdUsuarioIdAndIdAnoMes(Long usuarioId, String anoMes);
}
