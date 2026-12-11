package br.com.stocknex.componentes.relatorio;

import br.com.stocknex.componentes.model.Componente;
import br.com.stocknex.componentes.model.ComponenteFornecedor;
import br.com.stocknex.componentes.model.Fornecedor;
import br.com.stocknex.componentes.relatorio.ListaCompras.Item;
import br.com.stocknex.componentes.relatorio.ListaCompras.Resultado;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

// Testa a regra da lista de compras (só contas, sem banco de dados)
class ListaComprasTest {

    private Componente componente(Long id, int atual, int minimo, int maximo, String precoUnitario) {
        Componente c = new Componente();
        c.setId(id);
        c.setCodigo("C-" + id);
        c.setNome("Componente " + id);
        c.setQuantidade(atual);
        c.setEstoqueMinimo(minimo);
        c.setEstoqueMaximo(maximo);
        if (precoUnitario != null) c.setPrecoUnitario(new BigDecimal(precoUnitario));
        return c;
    }

    private ComponenteFornecedor preferencial(Componente c, String nome, String preco, Integer prazo) {
        Fornecedor f = new Fornecedor();
        f.setNome(nome);
        ComponenteFornecedor v = new ComponenteFornecedor();
        v.setComponente(c);
        v.setFornecedor(f);
        v.setPreferencial(true);
        v.setPrazoEntregaDias(prazo);
        if (preco != null) v.setPreco(new BigDecimal(preco));
        return v;
    }

    @Test
    void sugestaoVaiAteOEstoqueMaximo() {
        Componente c = componente(1L, 3, 10, 50, null);

        Resultado r = ListaCompras.montar(List.of(c), List.of());

        assertEquals(47, r.itens().get(0).sugestao());   // 50 - 3
    }

    @Test
    void usaOPrecoDoFornecedorPreferencialECalculaOCusto() {
        Componente c = componente(1L, 3, 10, 50, "9.99");
        ComponenteFornecedor v = preferencial(c, "Loja X", "0.25", 7);

        Resultado r = ListaCompras.montar(List.of(c), List.of(v));

        Item item = r.itens().get(0);
        assertSame(v, item.fornecedor());
        assertEquals(0, new BigDecimal("0.25").compareTo(item.preco()));
        assertEquals(0, new BigDecimal("11.75").compareTo(item.custo()));   // 47 x 0,25
        assertEquals(0, new BigDecimal("11.75").compareTo(r.custoTotal()));
        assertEquals(0, r.semPreco());
    }

    @Test
    void semPrecoNoFornecedorUsaOPrecoUnitarioDoComponente() {
        Componente c = componente(1L, 0, 10, 20, "2.00");
        ComponenteFornecedor v = preferencial(c, "Loja X", null, null);

        Resultado r = ListaCompras.montar(List.of(c), List.of(v));

        assertEquals(0, new BigDecimal("2.00").compareTo(r.itens().get(0).preco()));
        assertEquals(0, new BigDecimal("40.00").compareTo(r.itens().get(0).custo()));   // 20 x 2,00
    }

    @Test
    void semFornecedorMasComPrecoDoComponenteAindaCalculaCusto() {
        Componente c = componente(1L, 5, 10, 15, "1.50");

        Resultado r = ListaCompras.montar(List.of(c), List.of());

        assertNull(r.itens().get(0).fornecedor());
        assertEquals(0, new BigDecimal("15.00").compareTo(r.itens().get(0).custo()));   // 10 x 1,50
    }

    @Test
    void semNenhumPrecoOItemFicaSemPrecoENaoEntraNoTotal() {
        Componente comPreco = componente(1L, 0, 5, 10, "1.00");     // 10 x 1,00 = 10,00
        Componente semPreco = componente(2L, 0, 5, 10, null);

        Resultado r = ListaCompras.montar(List.of(comPreco, semPreco), List.of());

        assertEquals(2, r.itens().size());
        assertNull(r.itens().get(1).preco());
        assertNull(r.itens().get(1).custo());
        assertEquals(1, r.semPreco());
        assertEquals(0, new BigDecimal("10.00").compareTo(r.custoTotal()));
    }

    @Test
    void itemJaNoMaximoOuAcimaNaoEntraNaLista() {
        Componente c = componente(1L, 12, 15, 10, null);   // dados incoerentes: máximo menor que a quantidade

        Resultado r = ListaCompras.montar(List.of(c), List.of());

        assertTrue(r.itens().isEmpty());
        assertEquals(0, BigDecimal.ZERO.compareTo(r.custoTotal()));
    }

    @Test
    void precosComFracaoDeCentavoSaoArredondadosNoCusto() {
        Componente c = componente(1L, 0, 5, 100, null);
        ComponenteFornecedor v = preferencial(c, "Loja X", "0.0125", null);

        Resultado r = ListaCompras.montar(List.of(c), List.of(v));

        assertEquals(0, new BigDecimal("1.25").compareTo(r.itens().get(0).custo()));   // 100 x 0,0125
    }
}
