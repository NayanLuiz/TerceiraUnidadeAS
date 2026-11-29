package br.ufrn.pdm.alertas.dto;

import br.ufrn.pdm.alertas.models.Categoria;
import br.ufrn.pdm.alertas.models.Orcamento;

/** Orçamento com o gasto do mês (RF10). {@code percentual} é arredondado para baixo e pode passar de 100. */
public record OrcamentoResponse(
        Long id,
        Categoria categoria,
        long limiteCentavos,
        long gastoCentavos,
        long percentual) {

    public static OrcamentoResponse de(Orcamento o, long gastoCentavos) {
        long limite = o.getLimiteCentavos();
        return new OrcamentoResponse(o.getId(), o.getCategoria(), limite, gastoCentavos, gastoCentavos * 100 / limite);
    }
}
