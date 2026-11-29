package br.ufrn.pdm.alertas.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

/** Corpo de PUT /orcamentos/{id} (RF11). */
public record AlterarOrcamentoRequest(
        @NotNull(message = "é obrigatório")
        @Positive(message = "deve ser maior que zero")
        Long limiteCentavos) {
}
