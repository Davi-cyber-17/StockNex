package br.com.stocknex.componentes.model;

import jakarta.persistence.*;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

// Um componente a conferir dentro de um inventário.
// Se o componente for excluído, os itens dele nos inventários são apagados junto (histórico, como Movimentacao).
// A regra de bloquear a exclusão de componente em inventário EM_CONTAGEM fica no ComponenteController.
@Entity
@Table(name = "itens_inventario",
        uniqueConstraints = @UniqueConstraint(columnNames = {"inventario_id", "componente_id"}))
public class ItemInventario {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "inventario_id", nullable = false)
    private Inventario inventario;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "componente_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Componente componente;

    // Estoque do sistema quando a contagem começou (para avisar se mudou depois)
    @Column(nullable = false)
    private Integer quantidadeInicial;

    // Quantidade real digitada; vazio = ainda não contado
    private Integer quantidadeContada;

    // Diferença aplicada ao estoque no fechamento (contada - saldo anterior); só preenchida ao fechar
    private Integer ajusteAplicado;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public Inventario getInventario() { return inventario; }
    public void setInventario(Inventario inventario) { this.inventario = inventario; }
    public Componente getComponente() { return componente; }
    public void setComponente(Componente componente) { this.componente = componente; }
    public Integer getQuantidadeInicial() { return quantidadeInicial; }
    public void setQuantidadeInicial(Integer quantidadeInicial) { this.quantidadeInicial = quantidadeInicial; }
    public Integer getQuantidadeContada() { return quantidadeContada; }
    public void setQuantidadeContada(Integer quantidadeContada) { this.quantidadeContada = quantidadeContada; }
    public Integer getAjusteAplicado() { return ajusteAplicado; }
    public void setAjusteAplicado(Integer ajusteAplicado) { this.ajusteAplicado = ajusteAplicado; }
}
