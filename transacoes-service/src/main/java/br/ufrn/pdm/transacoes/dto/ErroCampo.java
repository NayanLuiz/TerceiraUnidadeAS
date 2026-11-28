package br.ufrn.pdm.transacoes.dto;

/** Item da lista "erros" do Problem Details (docs/05). Record mantém a ordem campo, mensagem no JSON. */
public record ErroCampo(String campo, String mensagem) {
}
