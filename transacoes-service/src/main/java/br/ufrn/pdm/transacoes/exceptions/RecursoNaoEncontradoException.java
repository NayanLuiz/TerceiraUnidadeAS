package br.ufrn.pdm.transacoes.exceptions;

/** Recurso inexistente ou de outro usuário. Vira 404 no ApiExceptionHandler. */
public class RecursoNaoEncontradoException extends RuntimeException {

    public RecursoNaoEncontradoException(String mensagem) {
        super(mensagem);
    }
}
