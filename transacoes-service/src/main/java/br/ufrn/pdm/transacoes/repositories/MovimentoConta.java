package br.ufrn.pdm.transacoes.repositories;

/** Soma das receitas menos a soma das despesas de uma conta (parte variável da RN06). */
public record MovimentoConta(Long contaId, Long movimentoCentavos) {
}
