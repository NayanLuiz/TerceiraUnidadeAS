package br.ufrn.pdm.alertas.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.time.YearMonth;

/** Alerta gerado por uma RegraAlerta ao processar uma despesa (RF13). */
@Entity
@Table(name = "alerta")
public class Alerta {

    public static final int MENSAGEM_MAX = 255;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoAlerta tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Categoria categoria;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "ano_mes", nullable = false, length = 7)
    private String anoMes;

    @Column(nullable = false, length = MENSAGEM_MAX)
    private String mensagem;

    /** Referência lógica à transação do transacoes-service, sem FK (docs/06). */
    @Column(name = "transacao_id", nullable = false)
    private Long transacaoId;

    @Column(nullable = false)
    private boolean lido;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    protected Alerta() {
        // exigido pelo JPA
    }

    public Alerta(Long usuarioId, TipoAlerta tipo, Categoria categoria, YearMonth anoMes,
                  String mensagem, Long transacaoId, Instant criadoEm) {
        this.usuarioId = usuarioId;
        this.tipo = tipo;
        this.categoria = categoria;
        this.anoMes = anoMes.toString();
        this.mensagem = mensagem.length() > MENSAGEM_MAX ? mensagem.substring(0, MENSAGEM_MAX) : mensagem;
        this.transacaoId = transacaoId;
        this.lido = false;
        this.criadoEm = criadoEm;
    }

    public Long getId() {
        return id;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public TipoAlerta getTipo() {
        return tipo;
    }

    public Categoria getCategoria() {
        return categoria;
    }

    public String getAnoMes() {
        return anoMes;
    }

    public String getMensagem() {
        return mensagem;
    }

    public Long getTransacaoId() {
        return transacaoId;
    }

    public boolean isLido() {
        return lido;
    }

    /** RF15. Idempotente. */
    public void marcarComoLido() {
        this.lido = true;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
