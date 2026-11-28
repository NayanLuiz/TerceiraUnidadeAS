package br.ufrn.pdm.transacoes.repositories;

import br.ufrn.pdm.transacoes.models.Categoria;
import br.ufrn.pdm.transacoes.models.Transacao;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface TransacaoRepository extends JpaRepository<Transacao, Long> {

    Optional<Transacao> findByIdAndUsuarioId(Long id, Long usuarioId);

    /**
     * Apaga a transação se ela for do usuário e devolve quantas linhas saíram (0 ou 1).
     * Tem transação própria, como o {@code save}, para o commit acontecer antes de o service
     * publicar o evento. Com dois DELETE simultâneos, o Postgres trava a linha e só um recebe 1.
     */
    @Modifying
    @Transactional
    @Query("DELETE FROM Transacao t WHERE t.id = :id AND t.usuarioId = :usuarioId")
    int removerDoUsuario(@Param("id") Long id, @Param("usuarioId") Long usuarioId);

    /** Transações do usuário no intervalo [inicio, fim], com filtros opcionais (null = sem filtro). */
    @Query("""
            SELECT t FROM Transacao t
            WHERE t.usuarioId = :usuarioId
              AND t.data BETWEEN :inicio AND :fim
              AND (:contaId IS NULL OR t.contaId = :contaId)
              AND (:categoria IS NULL OR t.categoria = :categoria)
            ORDER BY t.data DESC, t.id DESC
            """)
    List<Transacao> listar(@Param("usuarioId") Long usuarioId,
                           @Param("inicio") LocalDate inicio,
                           @Param("fim") LocalDate fim,
                           @Param("contaId") Long contaId,
                           @Param("categoria") Categoria categoria);

    /** Receitas menos despesas de cada conta do usuário. Contas sem transação não aparecem. */
    @Query("""
            SELECT new br.ufrn.pdm.transacoes.repositories.MovimentoConta(
                t.contaId,
                SUM(CASE WHEN t.natureza = br.ufrn.pdm.transacoes.models.Natureza.RECEITA
                         THEN t.valorCentavos ELSE -t.valorCentavos END))
            FROM Transacao t
            WHERE t.usuarioId = :usuarioId
            GROUP BY t.contaId
            """)
    List<MovimentoConta> movimentoPorConta(@Param("usuarioId") Long usuarioId);

    /** Receitas menos despesas de uma conta. Zero se ela não tem transações. */
    @Query("""
            SELECT COALESCE(SUM(CASE WHEN t.natureza = br.ufrn.pdm.transacoes.models.Natureza.RECEITA
                                     THEN t.valorCentavos ELSE -t.valorCentavos END), 0)
            FROM Transacao t
            WHERE t.contaId = :contaId
            """)
    long movimentoDaConta(@Param("contaId") Long contaId);
}
