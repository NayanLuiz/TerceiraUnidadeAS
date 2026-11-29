package br.ufrn.pdm.alertas.rules;

import br.ufrn.pdm.alertas.models.Alerta;
import br.ufrn.pdm.alertas.models.TipoAlerta;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * RN12: o gasto do mês cruza 80% do limite. Antes abaixo de 80%, depois entre 80% e 100% (inclusive).
 * Multiplicar em long (total * 100 vs limite * 80) evita arredondamento de ponto flutuante.
 */
@Component
public class ProximoDoTetoRule implements RegraAlerta {

    @Override
    public Optional<Alerta> avaliar(ContextoAvaliacao ctx) {
        long limite = ctx.limiteCentavos();
        boolean antesAbaixoDe80 = ctx.totalAntesCentavos() * 100 < limite * 80;
        boolean depoisEntre80e100 = ctx.totalDepoisCentavos() * 100 >= limite * 80
                && ctx.totalDepoisCentavos() <= limite;
        if (!(antesAbaixoDe80 && depoisEntre80e100)) {
            return Optional.empty();
        }
        String mensagem = "%s passou de 80%% do orçamento: %s de %s.".formatted(
                ctx.evento().categoria().rotulo(),
                Moeda.formatar(ctx.totalDepoisCentavos()),
                Moeda.formatar(limite));
        return Optional.of(ctx.alerta(TipoAlerta.PROXIMO_DO_TETO, mensagem));
    }
}
