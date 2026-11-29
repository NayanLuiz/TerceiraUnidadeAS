package br.ufrn.pdm.alertas.dto;

import br.ufrn.pdm.alertas.models.Categoria;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Corpo de POST /orcamentos (RF09). SALARIO é recusado no OrcamentoService (RN08). */
public record NovoOrcamentoRequest(
        @NotNull(message = "é obrigatório")
        Categoria categoria,

        @NotNull(message = "é obrigatório")
        @Positive(message = "deve ser maior que zero")
        Long limiteCentavos) {
}
