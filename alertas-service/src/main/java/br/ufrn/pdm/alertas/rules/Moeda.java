package br.ufrn.pdm.alertas.rules;

import java.util.Locale;

/** Formata centavos em reais no padrão brasileiro, ex.: 100000 → "R$ 1.000,00" (RN19). */
public final class Moeda {

    private Moeda() {
    }

    public static String formatar(long centavos) {
        String sinal = centavos < 0 ? "-" : "";
        long abs = Math.abs(centavos);
        String reais = String.format(Locale.ROOT, "%,d", abs / 100).replace(',', '.');
        return "%sR$ %s,%02d".formatted(sinal, reais, abs % 100);
    }
}
