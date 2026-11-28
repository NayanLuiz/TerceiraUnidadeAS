package br.ufrn.pdm.transacoes.repositories;

import br.ufrn.pdm.transacoes.models.Conta;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ContaRepository extends JpaRepository<Conta, Long> {

    List<Conta> findByUsuarioIdOrderByNomeAsc(Long usuarioId);

    /** Busca a conta só se ela for do usuário (RN04). */
    Optional<Conta> findByIdAndUsuarioId(Long id, Long usuarioId);
}
