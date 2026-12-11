package br.com.stocknex.componentes.relatorio;

import br.com.stocknex.componentes.model.Componente;
import br.com.stocknex.componentes.model.ComponenteFornecedor;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Regra da lista de compras (só contas, sem banco de dados):
//   sugestão = estoque máximo - quantidade atual (compra até encher o estoque);
//   preço = o do fornecedor preferencial; se ele não tiver preço, o preço unitário do componente;
//   se nenhum existir, o item fica "sem preço" e não entra no custo total.
public final class ListaCompras {
    private ListaCompras() {}

    // preco e custo são nulos quando não há preço; fornecedor é nulo quando não há preferencial
    public record Item(Componente componente, int sugestao, ComponenteFornecedor fornecedor,
                       BigDecimal preco, BigDecimal custo) {}

    public record Resultado(List<Item> itens, BigDecimal custoTotal, int semPreco) {}

    public static Resultado montar(List<Componente> abaixoDoMinimo, List<ComponenteFornecedor> preferenciais) {
        Map<Long, ComponenteFornecedor> preferencialPorComponente = new HashMap<>();
        for (ComponenteFornecedor v : preferenciais) {
            preferencialPorComponente.put(v.getComponente().getId(), v);
        }

        List<Item> itens = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        int semPreco = 0;

        for (Componente c : abaixoDoMinimo) {
            int atual = c.getQuantidade() == null ? 0 : c.getQuantidade();
            int maximo = c.getEstoqueMaximo() == null ? 0 : c.getEstoqueMaximo();
            int sugestao = maximo - atual;
            if (sugestao <= 0) continue;   // já está no máximo (ou acima): nada a comprar

            ComponenteFornecedor fornecedor = preferencialPorComponente.get(c.getId());
            BigDecimal preco = null;
            if (fornecedor != null && fornecedor.getPreco() != null) {
                preco = fornecedor.getPreco();
            } else if (c.getPrecoUnitario() != null) {
                preco = c.getPrecoUnitario();
            }

            BigDecimal custo = null;
            if (preco == null) {
                semPreco++;
            } else {
                custo = preco.multiply(BigDecimal.valueOf(sugestao)).setScale(2, RoundingMode.HALF_UP);
                total = total.add(custo);
            }
            itens.add(new Item(c, sugestao, fornecedor, preco, custo));
        }
        return new Resultado(itens, total, semPreco);
    }
}
