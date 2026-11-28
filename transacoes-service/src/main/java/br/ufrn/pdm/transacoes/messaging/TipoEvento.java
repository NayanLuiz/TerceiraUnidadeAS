package br.ufrn.pdm.transacoes.messaging;

public enum TipoEvento {
    TRANSACAO_CRIADA("transacao.criada"),
    TRANSACAO_REMOVIDA("transacao.removida");

    private final String routingKey;

    TipoEvento(String routingKey) {
        this.routingKey = routingKey;
    }

    public String routingKey() {
        return routingKey;
    }
}
