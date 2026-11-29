package br.ufrn.pdm.alertas.rules;

import br.ufrn.pdm.alertas.models.TipoAlerta;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static br.ufrn.pdm.alertas.rules.Contextos.despesa;
import static org.assertj.core.api.Assertions.assertThat;

/** RN14, limite 100000. O gasto anterior não importa, só o valor da despesa. */
class GastoAltoRuleTest {

    private final GastoAltoRule regra = new GastoAltoRule();

    @ParameterizedTest(name = "antes {0} + despesa {1} → alerta? {2}")
    @CsvSource({
            "    0, 30000, true",    // CT13: 30% é inclusivo
            "    0, 29999, false",   // 29,999%
            "70000, 40000, true",    // CT12
            "50000, 30000, true",    // CT14
            "53000, 29000, false",   // CT10
            "200000, 35000, true"    // orçamento já estourado não impede
    })
    void despesaDe30PorCentoOuMais(long antes, long valor, boolean dispara) {
        assertThat(regra.avaliar(despesa(antes, valor)).isPresent()).isEqualTo(dispara);
    }

    @Test
    void limiteQueNaoDivideExato() {   // 30% de 333 = 99,9: 99 não dispara, 100 dispara
        assertThat(regra.avaliar(despesa(0, 99, 333))).isEmpty();
        assertThat(regra.avaliar(despesa(0, 100, 333))).isPresent();
    }

    @Test
    void mensagemCitaADespesa() {
        assertThat(regra.avaliar(despesa(0, 35000))).get().satisfies(a -> {
            assertThat(a.getTipo()).isEqualTo(TipoAlerta.GASTO_ALTO);
            assertThat(a.getMensagem())
                    .isEqualTo("Gasto alto em Alimentação: \"Supermercado\" de R$ 350,00 é 35% do orçamento de R$ 1.000,00.");
        });
    }
}
