package br.ufrn.pdm.transacoes.dto;

import br.ufrn.pdm.transacoes.models.Categoria;
import br.ufrn.pdm.transacoes.models.Natureza;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

/** Corpo de POST /transacoes (RF03). As mesmas regras são conferidas no TransacaoService. */
public record NovaTransacaoRequest(
        @NotNull(message = "é obrigatório")
        Long contaId,

        @NotBlank(message = "é obrigatória")
        @Size(max = 120, message = "deve ter no máximo 120 caracteres")
        String descricao,

        @NotNull(message = "é obrigatório")
        @Positive(message = "deve ser maior que zero")
        Long valorCentavos,

        @NotNull(message = "é obrigatória")
        Natureza natureza,

        @NotNull(message = "é obrigatória")
        Categoria categoria,

        @NotNull(message = "é obrigatória")
        @PastOrPresent(message = "não pode ser futura")
        LocalDate data) {
}
