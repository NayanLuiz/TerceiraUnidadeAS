package br.ufrn.pdm.alertas.models;

import jakarta.persistence.Column;
import jakarta.persistence.Embeddable;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.io.Serializable;
import java.time.YearMonth;
import java.util.Objects;

/** Chave de gasto_mensal: (usuário, categoria, mês). O mês é texto 'AAAA-MM'. */
@Embeddable
public class GastoMensalId implements Serializable {

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Categoria categoria;

    /** CHAR(7) no banco: sem o JdbcTypeCode o Hibernate esperaria VARCHAR e o ddl-auto=validate falharia. */
    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "ano_mes", nullable = false, length = 7)
    private String anoMes;

    protected GastoMensalId() {
        // exigido pelo JPA
    }

    public GastoMensalId(Long usuarioId, Categoria categoria, YearMonth anoMes) {
        this.usuarioId = usuarioId;
        this.categoria = categoria;
        this.anoMes = anoMes.toString();
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public Categoria getCategoria() {
        return categoria;
    }

    public String getAnoMes() {
        return anoMes;
    }

    @Override
    public boolean equals(Object o) {
        return o instanceof GastoMensalId outro
                && Objects.equals(usuarioId, outro.usuarioId)
                && categoria == outro.categoria
                && Objects.equals(anoMes, outro.anoMes);
    }

    @Override
    public int hashCode() {
        return Objects.hash(usuarioId, categoria, anoMes);
    }
}
