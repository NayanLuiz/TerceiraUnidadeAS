package br.ufrn.pdm.alertas.repositories;

import br.ufrn.pdm.alertas.models.Categoria;
import br.ufrn.pdm.alertas.models.Orcamento;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface OrcamentoRepository extends JpaRepository<Orcamento, Long> {

    List<Orcamento> findByUsuarioIdOrderByCategoriaAsc(Long usuarioId);

    Optional<Orcamento> findByIdAndUsuarioId(Long id, Long usuarioId);

    Optional<Orcamento> findByUsuarioIdAndCategoria(Long usuarioId, Categoria categoria);

    boolean existsByUsuarioIdAndCategoria(Long usuarioId, Categoria categoria);
}
