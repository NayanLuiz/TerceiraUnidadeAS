package br.ufrn.pdm.alertas.rules;

import br.ufrn.pdm.alertas.models.Alerta;
import br.ufrn.pdm.alertas.models.TipoAlerta;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** RN14: uma única despesa vale 30% ou mais do limite da categoria. */
@Component
public class GastoAltoRule implements RegraAlerta {

    @Override
    public Optional<Alerta> avaliar(ContextoAvaliacao ctx) {
        long limite = ctx.limiteCentavos();
        long valor = ctx.evento().valorCentavos();
        if (valor * 100 < limite * 30) {
            return Optional.empty();
        }
        String mensagem = "Gasto alto em %s: \"%s\" de %s é %d%% do orçamento de %s.".formatted(
                ctx.evento().categoria().rotulo(),
                ctx.evento().descricao() == null ? "despesa" : ctx.evento().descricao(),
                Moeda.formatar(valor),
                valor * 100 / limite,
                Moeda.formatar(limite));
        return Optional.of(ctx.alerta(TipoAlerta.GASTO_ALTO, mensagem));
    }
}
