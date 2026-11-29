package br.ufrn.pdm.alertas.rules;

import br.ufrn.pdm.alertas.models.Alerta;
import br.ufrn.pdm.alertas.models.TipoAlerta;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static br.ufrn.pdm.alertas.rules.Contextos.despesa;
import static org.assertj.core.api.Assertions.assertThat;

/** RN12, limite 100000. */
class ProximoDoTetoRuleTest {

    private final ProximoDoTetoRule regra = new ProximoDoTetoRule();

    @ParameterizedTest(name = "antes {0} + despesa {1} → alerta? {2}")
    @CsvSource({
            "53000, 29000, true",    // CT10: 53% → 82%
            "50000, 30000, true",    // CT14: 80% exatos é inclusivo
            "50000, 29000, false",   // 79%: ainda não cruzou
            "79999,     1, true",    // 79,999% → 80%
            "50000, 50000, true",    // 100% exatos ainda é "próximo"
            "50000, 50001, false",   // passou de 100%: é TETO_ESTOURADO
            "70000, 40000, false",   // CT12: pulo direto de 70% para 110%
            "80000,  5000, false",   // já estava em 80%: não repete
            "82000, 25000, false",   // CT11: 82% → 107%
            "    0, 80000, true"     // primeira despesa já cruza
    })
    void cruzar80PorCento(long antes, long valor, boolean dispara) {
        assertThat(regra.avaliar(despesa(antes, valor)).isPresent()).isEqualTo(dispara);
    }

    @Test
    void mensagemComValoresEmReais() {   // RN19
        Optional<Alerta> alerta = regra.avaliar(despesa(53000, 29000));

        assertThat(alerta).get().satisfies(a -> {
            assertThat(a.getTipo()).isEqualTo(TipoAlerta.PROXIMO_DO_TETO);
            assertThat(a.getMensagem())
                    .isEqualTo("Alimentação passou de 80% do orçamento: R$ 820,00 de R$ 1.000,00.");
            assertThat(a.getTransacaoId()).isEqualTo(42L);
            assertThat(a.getAnoMes()).isEqualTo("2026-11");
            assertThat(a.isLido()).isFalse();
        });
    }
}
