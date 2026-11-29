package br.ufrn.pdm.alertas.exceptions;

/**
 * Regra de negócio violada (ex.: orçamento para SALARIO). Vira 400 no ApiExceptionHandler.
 * Com {@code campo}, a resposta tem o mesmo formato do @Valid: lista "erros" com campo e mensagem.
 */
public class RegraNegocioException extends RuntimeException {

    private final String campo;
    private final String mensagemCampo;

    /** Regra que não pertence a um campo específico. */
    public RegraNegocioException(String mensagem) {
        super(mensagem);
        this.campo = null;
        this.mensagemCampo = null;
    }

    /** Regra de um campo, ex.: {@code ("categoria", "não aceita SALARIO")}. */
    public RegraNegocioException(String campo, String mensagemCampo) {
        super(campo + " " + mensagemCampo);
        this.campo = campo;
        this.mensagemCampo = mensagemCampo;
    }

    /** Campo inválido, ou null se a regra não é de um campo. */
    public String getCampo() {
        return campo;
    }

    public String getMensagemCampo() {
        return mensagemCampo;
    }
}
