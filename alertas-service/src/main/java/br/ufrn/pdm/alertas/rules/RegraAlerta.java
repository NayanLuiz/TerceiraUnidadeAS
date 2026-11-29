package br.ufrn.pdm.alertas.rules;

import br.ufrn.pdm.alertas.models.Alerta;

import java.util.Optional;

/**
 * Estratégia de alerta (padrão Strategy, docs/07). Cada regra é um @Component;
 * o AlertaService recebe todas pela injeção de List&lt;RegraAlerta&gt;.
 * Regra nova = classe nova, sem mudar o AlertaService (OCP).
 */
public interface RegraAlerta {

    /** Devolve o alerta se a despesa do contexto dispara esta regra. */
    Optional<Alerta> avaliar(ContextoAvaliacao ctx);
}
