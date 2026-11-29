package br.ufrn.pdm.alertas.exceptions;

/** Recurso já existe, ex.: segundo orçamento na mesma categoria (RN07). Vira 409 no ApiExceptionHandler. */
public class ConflitoException extends RuntimeException {

    public ConflitoException(String mensagem) {
        super(mensagem);
    }
}
