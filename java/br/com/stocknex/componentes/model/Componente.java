package br.com.stocknex.componentes.model;

import jakarta.persistence.*;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

@Entity
@Table(name = "componentes")
public class Componente {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @NotBlank(message = "Informe o código do componente.")
    @Size(max = 30)
    @Column(nullable = false, unique = true, length = 30)
    private String codigo;

    @NotBlank(message = "Informe o nome do componente.")
    @Size(max = 120)
    @Column(nullable = false, length = 120)
    private String nome;

    @Size(max = 100)
    private String fabricante;

    @Size(max = 255)
    private String descricao;

    @NotBlank(message = "Informe a localização do componente.")
    @Size(max = 150)
    @Column(nullable = false, length = 150)
    private String localizacao;

    @NotNull(message = "Informe a quantidade atual.")
    @Min(value = 0, message = "A quantidade não pode ser negativa.")
    @Column(nullable = false)
    private Integer quantidade = 0;

    @NotNull(message = "Informe o estoque mínimo.")
    @Min(value = 0, message = "O estoque mínimo não pode ser negativo.")
    @Column(nullable = false)
    private Integer estoqueMinimo = 0;

    @NotNull(message = "Informe o estoque máximo.")
    @Min(value = 0, message = "O estoque máximo não pode ser negativo.")
    @Column(nullable = false)
    private Integer estoqueMaximo = 0;

    // Novo (Fase 1.1): categoria opcional (coluna categoria_id aceita nulo)
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "categoria_id")
    private Categoria categoria;

    // Novo (Fase 1.2): gaveta opcional (localização estruturada). O texto "localizacao" continua valendo.
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "gaveta_id")
    private Gaveta gaveta;

    // Novo (Fase 1.4): preço unitário opcional. Se vazio, vale o preço do fornecedor preferencial.
    @DecimalMin(value = "0.0", message = "O preço unitário não pode ser negativo.")
    @Digits(integer = 8, fraction = 4, message = "Informe um preço válido (até 4 casas decimais).")
    @Column(precision = 12, scale = 4)
    private BigDecimal precoUnitario;

    public String getStatusEstoque() {
        if (quantidade == null || estoqueMinimo == null || estoqueMaximo == null) return "Não definido";
        if (quantidade < estoqueMinimo) return "Abaixo do mínimo";
        if (quantidade > estoqueMaximo) return "Acima do máximo";
        return "Adequado";
    }

    @PrePersist @PreUpdate
    private void validarFaixaEstoque() {
        if (estoqueMinimo != null && estoqueMaximo != null && estoqueMinimo > estoqueMaximo) {
            throw new IllegalArgumentException("O estoque mínimo não pode ser maior que o estoque máximo.");
        }
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getCodigo() { return codigo; }
    public void setCodigo(String codigo) { this.codigo = codigo; }
    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }
    public String getFabricante() { return fabricante; }
    public void setFabricante(String fabricante) { this.fabricante = fabricante; }
    public String getDescricao() { return descricao; }
    public void setDescricao(String descricao) { this.descricao = descricao; }
    public String getLocalizacao() { return localizacao; }
    public void setLocalizacao(String localizacao) { this.localizacao = localizacao; }
    public Integer getQuantidade() { return quantidade; }
    public void setQuantidade(Integer quantidade) { this.quantidade = quantidade; }
    public Integer getEstoqueMinimo() { return estoqueMinimo; }
    public void setEstoqueMinimo(Integer estoqueMinimo) { this.estoqueMinimo = estoqueMinimo; }
    public Integer getEstoqueMaximo() { return estoqueMaximo; }
    public void setEstoqueMaximo(Integer estoqueMaximo) { this.estoqueMaximo = estoqueMaximo; }
    public Categoria getCategoria() { return categoria; }
    public void setCategoria(Categoria categoria) { this.categoria = categoria; }
    public Gaveta getGaveta() { return gaveta; }
    public void setGaveta(Gaveta gaveta) { this.gaveta = gaveta; }
    public BigDecimal getPrecoUnitario() { return precoUnitario; }
    public void setPrecoUnitario(BigDecimal precoUnitario) { this.precoUnitario = precoUnitario; }
}
