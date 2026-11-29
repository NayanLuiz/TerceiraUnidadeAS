package br.ufrn.pdm.alertas.rules;

import br.ufrn.pdm.alertas.models.TipoAlerta;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static br.ufrn.pdm.alertas.rules.Contextos.despesa;
import static org.assertj.core.api.Assertions.assertThat;

/** RN13, limite 100000. */
class TetoEstouradoRuleTest {

    private final TetoEstouradoRule regra = new TetoEstouradoRule();

    @ParameterizedTest(name = "antes {0} + despesa {1} → alerta? {2}")
    @CsvSource({
            "82000, 25000, true",     // CT11: 82% → 107%
            "70000, 40000, true",     // CT12: 70% → 110%
            "50000, 50000, false",    // 100% exatos não estourou
            "50000, 50001, true",     // 100,001%
            "100000,    1, true",     // estava em 100% exatos
            "100001,    1, false",    // já estava estourado: não repete
            "53000, 29000, false"     // CT10: 82%
    })
    void ultrapassarOLimite(long antes, long valor, boolean dispara) {
        assertThat(regra.avaliar(despesa(antes, valor)).isPresent()).isEqualTo(dispara);
    }

    @Test
    void mensagemComValoresEmReais() {
        assertThat(regra.avaliar(despesa(82000, 25000))).get().satisfies(a -> {
            assertThat(a.getTipo()).isEqualTo(TipoAlerta.TETO_ESTOURADO);
            assertThat(a.getMensagem()).isEqualTo("Alimentação estourou o orçamento: R$ 1.070,00 de R$ 1.000,00.");
        });
    }
}
