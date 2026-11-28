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

@Entity
@Table(name = "conta")
public class Conta {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "usuario_id", nullable = false)
    private Long usuarioId;

    @Column(nullable = false, length = 60)
    private String nome;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TipoConta tipo;

    @Column(name = "saldo_inicial_centavos", nullable = false)
    private long saldoInicialCentavos;

    @Column(name = "criada_em", nullable = false)
    private Instant criadaEm;

    protected Conta() {
        // exigido pelo JPA
    }

    public Conta(Long usuarioId, String nome, TipoConta tipo, long saldoInicialCentavos, Instant criadaEm) {
        this.usuarioId = usuarioId;
        this.nome = nome;
        this.tipo = tipo;
        this.saldoInicialCentavos = saldoInicialCentavos;
        this.criadaEm = criadaEm;
    }

    public Long getId() {
        return id;
    }

    public Long getUsuarioId() {
        return usuarioId;
    }

    public String getNome() {
        return nome;
    }

    public TipoConta getTipo() {
        return tipo;
    }

    public long getSaldoInicialCentavos() {
        return saldoInicialCentavos;
    }

    public Instant getCriadaEm() {
        return criadaEm;
    }
}
