package br.ufrn.pdm.alertas.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

/** Teto mensal de gasto de um usuário numa categoria (RF09). No máximo um por categoria (RN07). */
@Entity
@Table(name = "orcamento")
public class Orcamento {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Categoria categoria;

    @Column(name = "limite_centavos", nullable = false)
    private long limiteCentavos;

    @Column(name = "criado_em", nullable = false)
    private Instant criadoEm;

    protected Orcamento() {
        // exigido pelo JPA
    }

    public Orcamento(Long usuarioId, Categoria categoria, long limiteCentavos, Instant criadoEm) {
        this.usuarioId = usuarioId;
        this.categoria = categoria;
        this.limiteCentavos = limiteCentavos;
        this.criadoEm = criadoEm;
    }

    public Long getId() {
        return id;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public Categoria getCategoria() {
        return categoria;
    }

    public long getLimiteCentavos() {
        return limiteCentavos;
    }

    public void alterarLimite(long limiteCentavos) {
        this.limiteCentavos = limiteCentavos;
    }

    public Instant getCriadoEm() {
        return criadoEm;
    }
}
