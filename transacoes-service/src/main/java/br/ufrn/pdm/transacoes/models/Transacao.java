package br.ufrn.pdm.transacoes.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "transacao")
public class Transacao {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    /** FK para conta.id. Guardado como id para a entidade não carregar a conta à toa. */
    @Column(name = "conta_id", nullable = false)
    private Long contaId;

    @Column(nullable = false, length = 120)
    private String descricao;

    /** Sempre positivo, em centavos (RN01). A natureza diz se entra ou sai. */
    @Column(name = "valor_centavos", nullable = false)
    private long valorCentavos;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private Natureza natureza;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Categoria categoria;

    @Column(nullable = false)
    private LocalDate data;

    @Column(name = "criada_em", nullable = false)
    private Instant criadaEm;

    protected Transacao() {
        // exigido pelo JPA
    }

    public Transacao(Long usuarioId, Long contaId, String descricao, long valorCentavos,
                     Natureza natureza, Categoria categoria, LocalDate data, Instant criadaEm) {
        this.usuarioId = usuarioId;
        this.contaId = contaId;
        this.descricao = descricao;
        this.valorCentavos = valorCentavos;
        this.natureza = natureza;
        this.categoria = categoria;
        this.data = data;
        this.criadaEm = criadaEm;
    }

    public Long getId() {
        return id;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public Long getContaId() {
        return contaId;
    }

    public String getDescricao() {
        return descricao;
    }

    public long getValorCentavos() {
        return valorCentavos;
    }

    public Natureza getNatureza() {
        return natureza;
    }

    public Categoria getCategoria() {
        return categoria;
    }

    public LocalDate getData() {
        return data;
    }

    public Instant getCriadaEm() {
        return criadaEm;
    }
}
