package br.com.stocknex.componentes.relatorio;

import java.util.Arrays;
import java.util.Optional;

// Os relatórios do sistema. O "slug" é o pedaço da URL (/relatorios/{slug}).
public enum RelatorioTipo {
    INVENTARIO("inventario", "Inventário atual",
            "Todos os componentes com quantidade, estoque mínimo, máximo e situação.", false, false),
    CRITICOS("criticos", "Itens críticos",
            "Componentes com quantidade abaixo do estoque mínimo.", false, false),
    MOVIMENTACOES("movimentacoes", "Movimentações por período",
            "Entradas, saídas e ajustes de estoque em um período, com saldo antes e depois.", true, true),
    CONSUMO("consumo", "Consumo por componente",
            "O que foi consumido (saídas e baixas de BOM) em um período, com a média por mês.", true, false),
    VALOR("valor", "Valor em estoque",
            "Quantidade x preço de cada item e o valor total. Itens sem preço aparecem como \"sem preço\".", false, false),
    COMPRAS("compras", "Lista de compras",
            "Itens abaixo do mínimo, com sugestão de compra até o máximo e o fornecedor preferencial.", false, false);

    private final String slug;
    private final String titulo;
    private final String descricao;
    private final boolean usaPeriodo;
    private final boolean usaTipo;

    RelatorioTipo(String slug, String titulo, String descricao, boolean usaPeriodo, boolean usaTipo) {
        this.slug = slug;
        this.titulo = titulo;
        this.descricao = descricao;
        this.usaPeriodo = usaPeriodo;
        this.usaTipo = usaTipo;
    }

    public String getSlug() { return slug; }
    public String getTitulo() { return titulo; }
    public String getDescricao() { return descricao; }
    public boolean isUsaPeriodo() { return usaPeriodo; }
    public boolean isUsaTipo() { return usaTipo; }

    public static Optional<RelatorioTipo> porSlug(String slug) {
        return Arrays.stream(values()).filter(t -> t.slug.equals(slug)).findFirst();
    }
}
