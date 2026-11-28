package br.ufrn.pdm.transacoes.dto;

import br.ufrn.pdm.transacoes.models.TipoConta;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Corpo de POST /contas (RF01, RN05). */
public record NovaContaRequest(
        @NotBlank(message = "é obrigatório")
        @Size(max = 60, message = "deve ter no máximo 60 caracteres")
        String nome,

        @NotNull(message = "é obrigatório")
        TipoConta tipo,

        /* Pode ser zero ou negativo (RN05). */
        @NotNull(message = "é obrigatório")
        Long saldoInicialCentavos) {
}
