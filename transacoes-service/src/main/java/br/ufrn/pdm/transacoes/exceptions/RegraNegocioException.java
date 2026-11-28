package br.ufrn.pdm.transacoes.exceptions;

/** Regra de negócio violada (ex.: data futura). Vira 400 no ApiExceptionHandler. */
public class RegraNegocioException extends RuntimeException {

    public RegraNegocioException(String mensagem) {
        super(mensagem);
    }
}
