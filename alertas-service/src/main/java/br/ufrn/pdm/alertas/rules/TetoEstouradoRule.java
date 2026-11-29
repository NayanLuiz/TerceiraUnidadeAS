package br.ufrn.pdm.alertas.rules;

import br.ufrn.pdm.alertas.models.Alerta;
import br.ufrn.pdm.alertas.models.TipoAlerta;
import org.springframework.stereotype.Component;

import java.util.Optional;

/** RN13: o gasto do mês ultrapassa o limite. Antes em até 100%, depois acima de 100%. */
@Component
public class TetoEstouradoRule implements RegraAlerta {

    @Override
    public Optional<Alerta> avaliar(ContextoAvaliacao ctx) {
        long limite = ctx.limiteCentavos();
        if (!(ctx.totalAntesCentavos() <= limite && ctx.totalDepoisCentavos() > limite)) {
            return Optional.empty();
        }
        String mensagem = "%s estourou o orçamento: %s de %s.".formatted(
                ctx.evento().categoria().rotulo(),
                Moeda.formatar(ctx.totalDepoisCentavos()),
                Moeda.formatar(limite));
        return Optional.of(ctx.alerta(TipoAlerta.TETO_ESTOURADO, mensagem));
    }
}
