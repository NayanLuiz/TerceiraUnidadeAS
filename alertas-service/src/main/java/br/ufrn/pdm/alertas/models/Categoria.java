package br.ufrn.pdm.alertas.models;

/**
 * Categorias de transação. Cópia do enum do transacoes-service: os dois serviços
 * só compartilham o contrato do evento (docs/03). O rótulo vai nas mensagens de alerta (RN19).
 */
public enum Categoria {
    ALIMENTACAO("Alimentação"),
    MORADIA("Moradia"),
    TRANSPORTE("Transporte"),
    SAUDE("Saúde"),
    EDUCACAO("Educação"),
    LAZER("Lazer"),
    SALARIO("Salário"),
    OUTROS("Outros");

    private final String rotulo;

    Categoria(String rotulo) {
        this.rotulo = rotulo;
    }

    public String rotulo() {
        return rotulo;
    }
}
