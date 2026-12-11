package br.com.stocknex.componentes.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

// Vínculo entre um componente e um fornecedor (preço, prazo e link de compra).
// Um componente pode ter vários fornecedores, mas só um deles é o preferencial.
@Entity
@Table(name = "componente_fornecedores",
        uniqueConstraints = @UniqueConstraint(columnNames = {"componente_id", "fornecedor_id"}))
public class ComponenteFornecedor {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "componente_id", nullable = false)
    private Componente componente;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "fornecedor_id", nullable = false)
    private Fornecedor fornecedor;

    // Preço unitário (opcional). Quatro casas decimais porque resistores custam frações de centavo.
    @Column(precision = 12, scale = 4)
    private BigDecimal preco;

    // Prazo de entrega em dias (opcional)
    private Integer prazoEntregaDias;

    @Size(max = 500, message = "O link de compra deve ter no máximo 500 caracteres.")
    @Column(length = 500)
    private String linkCompra;

    // Só um vínculo por componente pode ser preferencial (regra no ComponenteFornecedorService)
    @Column(nullable = false)
    private boolean preferencial = false;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Componente getComponente() { return componente; }
    public void setComponente(Componente componente) { this.componente = componente; }
    public Fornecedor getFornecedor() { return fornecedor; }
    public void setFornecedor(Fornecedor fornecedor) { this.fornecedor = fornecedor; }
    public BigDecimal getPreco() { return preco; }
    public void setPreco(BigDecimal preco) { this.preco = preco; }
    public Integer getPrazoEntregaDias() { return prazoEntregaDias; }
    public void setPrazoEntregaDias(Integer prazoEntregaDias) { this.prazoEntregaDias = prazoEntregaDias; }
    public String getLinkCompra() { return linkCompra; }
    public void setLinkCompra(String linkCompra) { this.linkCompra = linkCompra; }
    public boolean isPreferencial() { return preferencial; }
    public void setPreferencial(boolean preferencial) { this.preferencial = preferencial; }
}