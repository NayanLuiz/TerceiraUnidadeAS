package br.ufrn.pdm.alertas.rules;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import static org.assertj.core.api.Assertions.assertThat;

class MoedaTest {

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "0         | R$ 0,00",
            "5         | R$ 0,05",
            "82000     | R$ 820,00",
            "100000    | R$ 1.000,00",
            "123456789 | R$ 1.234.567,89",
            "-150      | -R$ 1,50"
    })
    void formataEmReais(long centavos, String esperado) {
        assertThat(Moeda.formatar(centavos)).isEqualTo(esperado);
    }
}
