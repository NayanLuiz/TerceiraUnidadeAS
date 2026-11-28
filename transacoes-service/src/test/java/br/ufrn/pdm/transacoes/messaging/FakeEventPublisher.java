package br.ufrn.pdm.transacoes.messaging;

import java.util.ArrayList;
import java.util.List;

/** EventPublisher de teste: guarda os eventos numa lista, sem RabbitMQ (DIP, docs/07). */
public class FakeEventPublisher implements EventPublisher {

    private final List<TransacaoEvent> publicados = new ArrayList<>();

    @Override
    public void publicar(TransacaoEvent evento) {
        publicados.add(evento);
    }

    public List<TransacaoEvent> publicados() {
        return publicados;
    }
}
