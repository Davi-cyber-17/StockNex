package br.com.stocknex.componentes.model;

import java.time.LocalDateTime;

import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

// Registra cada mudança de estoque de um componente (histórico)
@Entity
@Table(name = "movimentacoes")
public class Movimentacao {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Ao excluir o componente, o banco apaga o histórico dele junto (ON DELETE CASCADE)
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "componente_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Componente componente;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TipoMovimentacao tipo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private OrigemMovimentacao origem;

    // Valor absoluto da movimentação (sempre positivo)
    @Min(1)
    @Column(nullable = false)
    private Integer quantidade;

    // Quantidade do componente logo antes da movimentação
    @Column(nullable = false)
    private Integer saldoAnterior;

    // Quantidade do componente logo depois da movimentação
    // A direção de um ajuste é: saldoApos - saldoAnterior
    @Column(nullable = false)
    private Integer saldoApos;

    @Column(nullable = false)
    private LocalDateTime dataHora;

    @Size(max = 255)
    @Column(length = 255)
    private String observacao;

    // Preenche a data e hora automaticamente na criação
    @PrePersist
    private void definirDataHora() {
        if (dataHora == null) dataHora = LocalDateTime.now();
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Componente getComponente() { return componente; }
    public void setComponente(Componente componente) { this.componente = componente; }
    public TipoMovimentacao getTipo() { return tipo; }
    public void setTipo(TipoMovimentacao tipo) { this.tipo = tipo; }
    public OrigemMovimentacao getOrigem() { return origem; }
    public void setOrigem(OrigemMovimentacao origem) { this.origem = origem; }
    public Integer getQuantidade() { return quantidade; }
    public void setQuantidade(Integer quantidade) { this.quantidade = quantidade; }
    public Integer getSaldoAnterior() { return saldoAnterior; }
    public void setSaldoAnterior(Integer saldoAnterior) { this.saldoAnterior = saldoAnterior; }
    public Integer getSaldoApos() { return saldoApos; }
    public void setSaldoApos(Integer saldoApos) { this.saldoApos = saldoApos; }
    public LocalDateTime getDataHora() { return dataHora; }
    public void setDataHora(LocalDateTime dataHora) { this.dataHora = dataHora; }
    public String getObservacao() { return observacao; }
    public void setObservacao(String observacao) { this.observacao = observacao; }
}