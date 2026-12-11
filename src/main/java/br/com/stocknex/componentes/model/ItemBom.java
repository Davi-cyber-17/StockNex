package br.com.stocknex.componentes.model;

import jakarta.persistence.*;

// Um item da lista de materiais (BOM): quantos de um componente entram em UMA unidade do produto.
// O mesmo componente não pode se repetir no mesmo produto.
@Entity
@Table(name = "itens_bom",
        uniqueConstraints = @UniqueConstraint(columnNames = {"produto_id", "componente_id"}))
public class ItemBom {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "produto_id", nullable = false)
    private Produto produto;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "componente_id", nullable = false)
    private Componente componente;

    // Quantidade por unidade montada (inteiro maior que zero; a regra fica no BomService)
    @Column(nullable = false)
    private Integer quantidade;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Produto getProduto() { return produto; }
    public void setProduto(Produto produto) { this.produto = produto; }
    public Componente getComponente() { return componente; }
    public void setComponente(Componente componente) { this.componente = componente; }
    public Integer getQuantidade() { return quantidade; }
    public void setQuantidade(Integer quantidade) { this.quantidade = quantidade; }
}
