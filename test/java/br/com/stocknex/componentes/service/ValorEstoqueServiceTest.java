package br.com.stocknex.componentes.service;

import br.com.stocknex.componentes.model.Componente;
import br.com.stocknex.componentes.model.ComponenteFornecedor;
import br.com.stocknex.componentes.model.Fornecedor;
import br.com.stocknex.componentes.service.ValorEstoqueService.ItemValor;
import br.com.stocknex.componentes.service.ValorEstoqueService.Resumo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

// Testa o cálculo do valor em estoque (sem banco de dados)
class ValorEstoqueServiceTest {

    private ValorEstoqueService service;

    @BeforeEach
    void preparar() {
        // montarResumo não usa os repositórios, então podem ser nulos aqui
        service = new ValorEstoqueService(null, null);
    }

    private Componente componente(Long id, int quantidade, String precoUnitario) {
        Componente c = new Componente();
        c.setId(id);
        c.setCodigo("C-" + id);
        c.setQuantidade(quantidade);
        if (precoUnitario != null) c.setPrecoUnitario(new BigDecimal(precoUnitario));
        return c;
    }

    private ComponenteFornecedor preferencial(Componente c, String nomeFornecedor, String preco) {
        Fornecedor f = new Fornecedor();
        f.setNome(nomeFornecedor);
        ComponenteFornecedor v = new ComponenteFornecedor();
        v.setComponente(c);
        v.setFornecedor(f);
        v.setPreferencial(true);
        if (preco != null) v.setPreco(new BigDecimal(preco));
        return v;
    }

    @Test
    void precoDoComponenteVale_maisQueODoFornecedor() {
        Componente c = componente(1L, 10, "2.50");

        Resumo r = service.montarResumo(List.of(c), List.of(preferencial(c, "Loja X", "9.99")));

        ItemValor item = r.itens().get(0);
        assertEquals(0, new BigDecimal("2.50").compareTo(item.precoUnitario()));
        assertEquals("Informado no componente", item.origem());
        assertEquals(0, new BigDecimal("25.00").compareTo(item.valor()));
    }

    @Test
    void semPrecoNoComponenteUsaOFornecedorPreferencial() {
        Componente c = componente(1L, 100, null);

        Resumo r = service.montarResumo(List.of(c), List.of(preferencial(c, "Loja X", "0.0125")));

        ItemValor item = r.itens().get(0);
        assertEquals("Fornecedor preferencial: Loja X", item.origem());
        assertEquals(0, new BigDecimal("1.25").compareTo(item.valor()));
    }

    @Test
    void semNenhumPrecoOItemFicaSemPrecoENaoZero() {
        Componente c = componente(1L, 50, null);

        Resumo r = service.montarResumo(List.of(c), List.of());

        ItemValor item = r.itens().get(0);
        assertFalse(item.temPreco());
        assertNull(item.valor());
        assertEquals("sem preço", item.valorFormatado());
        assertEquals(1, r.itensSemPreco());
    }

    @Test
    void preferencialSemPrecoTambemFicaSemPreco() {
        Componente c = componente(1L, 50, null);

        Resumo r = service.montarResumo(List.of(c), List.of(preferencial(c, "Loja X", null)));

        assertFalse(r.itens().get(0).temPreco());
    }

    @Test
    void totalIgnoraItensSemPrecoEConta_osDoisGrupos() {
        Componente a = componente(1L, 10, "2.00");      // 20,00
        Componente b = componente(2L, 5, null);         // sem preço
        Componente c = componente(3L, 3, null);         // via fornecedor: 3 x 1,50 = 4,50

        Resumo r = service.montarResumo(List.of(a, b, c), List.of(preferencial(c, "Loja X", "1.50")));

        assertEquals(0, new BigDecimal("24.50").compareTo(r.valorTotal()));
        assertEquals(2, r.itensComPreco());
        assertEquals(1, r.itensSemPreco());
    }

    @Test
    void quantidadeZeroComPrecoDaZeroReaisEContaComoItemComPreco() {
        Componente c = componente(1L, 0, "5.00");

        Resumo r = service.montarResumo(List.of(c), List.of());

        assertTrue(r.itens().get(0).temPreco());
        assertEquals(0, BigDecimal.ZERO.compareTo(r.itens().get(0).valor()));
        assertEquals(1, r.itensComPreco());
        assertEquals(0, r.itensSemPreco());
    }
}
