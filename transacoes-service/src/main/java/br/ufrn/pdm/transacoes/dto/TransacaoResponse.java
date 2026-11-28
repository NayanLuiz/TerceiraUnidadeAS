package br.ufrn.pdm.transacoes.dto;

import br.ufrn.pdm.transacoes.models.Categoria;
import br.ufrn.pdm.transacoes.models.Natureza;
import br.ufrn.pdm.transacoes.models.Transacao;

import java.time.Instant;
import java.time.LocalDate;

public record TransacaoResponse(
        Long id,
        Long contaId,
        String descricao,
        long valorCentavos,
        Natureza natureza,
        Categoria categoria,
        LocalDate data,
        Instant criadaEm) {

    public static TransacaoResponse de(Transacao t) {
        return new TransacaoResponse(
                t.getId(),
                t.getContaId(),
                t.getDescricao(),
                t.getValorCentavos(),
                t.getNatureza(),
                t.getCategoria(),
                t.getData(),
                t.getCriadaEm());
    }
}
