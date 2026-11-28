package br.ufrn.pdm.transacoes.dto;

import br.ufrn.pdm.transacoes.models.Conta;
import br.ufrn.pdm.transacoes.models.TipoConta;

public record ContaResponse(
        Long id,
        String nome,
        TipoConta tipo,
        long saldoInicialCentavos,
        long saldoAtualCentavos) {

    /** @param movimentoCentavos receitas menos despesas da conta (RN06) */
    public static ContaResponse de(Conta conta, long movimentoCentavos) {
        return new ContaResponse(
                conta.getId(),
                conta.getNome(),
                conta.getTipo(),
                conta.getSaldoInicialCentavos(),
                conta.getSaldoInicialCentavos() + movimentoCentavos);
    }
}
