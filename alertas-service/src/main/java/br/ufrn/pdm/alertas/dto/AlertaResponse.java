package br.ufrn.pdm.alertas.dto;

import br.ufrn.pdm.alertas.models.Alerta;
import br.ufrn.pdm.alertas.models.Categoria;
import br.ufrn.pdm.alertas.models.TipoAlerta;

import java.time.Instant;

/** Item de GET /alertas (RF14). */
public record AlertaResponse(
        Long id,
        TipoAlerta tipo,
        Categoria categoria,
        String anoMes,
        String mensagem,
        Long transacaoId,
        boolean lido,
        Instant criadoEm) {

    public static AlertaResponse de(Alerta a) {
        return new AlertaResponse(a.getId(), a.getTipo(), a.getCategoria(), a.getAnoMes(),
                a.getMensagem(), a.getTransacaoId(), a.isLido(), a.getCriadoEm());
    }
}
