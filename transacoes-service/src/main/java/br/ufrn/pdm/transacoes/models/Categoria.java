package br.ufrn.pdm.transacoes.models;

/**
 * Categorias de transação. O alertas-service tem a sua própria cópia deste enum:
 * os dois serviços só compartilham o contrato do evento (docs/03).
 */
public enum Categoria {
    ALIMENTACAO,
    MORADIA,
    TRANSPORTE,
    SAUDE,
    EDUCACAO,
    LAZER,
    SALARIO,
    OUTROS
}
