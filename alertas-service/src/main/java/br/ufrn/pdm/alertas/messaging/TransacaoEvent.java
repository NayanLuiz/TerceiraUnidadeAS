package br.ufrn.pdm.alertas.messaging;

import br.ufrn.pdm.alertas.models.Categoria;
import br.ufrn.pdm.alertas.models.Natureza;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.UUID;

/**
 * Contrato do evento, versão 1 (docs/04-comunicacao-eventos.md). Cópia do record do transacoes-service.
 * Campos em tipos objeto para detectar ausência (ver {@link #problema()}).
 * Campos desconhecidos são ignorados: adicionar campo opcional no produtor não quebra o consumidor.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record TransacaoEvent(
        UUID eventId,
        TipoEvento tipo,
        Integer versao,
        Instant ocorridoEm,
        Long transacaoId,
        Long usuarioId,
        String descricao,
        Categoria categoria,
        Natureza natureza,
        Long valorCentavos,
        LocalDate data) {

    public static final int VERSAO_SUPORTADA = 1;

    /** Mês do gasto: o da data da transação, não o do processamento (RN09). */
    public YearMonth anoMes() {
        return YearMonth.from(data);
    }

    public boolean despesa() {
        return natureza == Natureza.DESPESA;
    }

    /** Descreve o primeiro problema do evento, ou null se ele está de acordo com o contrato. */
    public String problema() {
        if (eventId == null) return "eventId ausente";
        if (tipo == null) return "tipo ausente";
        if (versao == null || versao != VERSAO_SUPORTADA) return "versao não suportada: " + versao;
        if (transacaoId == null) return "transacaoId ausente";
        if (usuarioId == null) return "usuarioId ausente";
        if (categoria == null) return "categoria ausente";
        if (natureza == null) return "natureza ausente";
        if (valorCentavos == null || valorCentavos <= 0) return "valorCentavos deve ser maior que zero";
        if (data == null) return "data ausente";
        return null;
    }
}
