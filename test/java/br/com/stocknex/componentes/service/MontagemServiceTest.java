package br.com.stocknex.componentes.service;

import br.com.stocknex.componentes.model.*;
import br.com.stocknex.componentes.repository.ComponenteRepository;
import br.com.stocknex.componentes.repository.ItemBomRepository;
import br.com.stocknex.componentes.repository.MovimentacaoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// Testa a montagem usando o MovimentacaoService de verdade (só os repositórios são simulados)
@ExtendWith(MockitoExtension.class)
class MontagemServiceTest {

    @Mock private ItemBomRepository itemRepository;
    @Mock private ComponenteRepository componenteRepository;
    @Mock private MovimentacaoRepository movimentacaoRepository;

    private MontagemService service;
    private Produto produto;
    private Componente resistor;   // 2 por unidade
    private Componente capacitor;  // 1 por unidade
    private List<ItemBom> itens;

    @BeforeEach
    void preparar() {
        MovimentacaoService movimentacaoService = new MovimentacaoService(movimentacaoRepository, componenteRepository);
        service = new MontagemService(itemRepository, componenteRepository, movimentacaoService);

        produto = new Produto();
        produto.setId(1L);
        produto.setNome("Placa X");
        resistor = componente(10L, "Resistor 10K", 100);
        capacitor = componente(11L, "Capacitor 100nF", 50);
        itens = List.of(item(resistor, 2), item(capacitor, 1));
    }

    private Componente componente(Long id, String nome, int quantidade) {
        Componente c = new Componente();
        c.setId(id);
        c.setNome(nome);
        c.setQuantidade(quantidade);
        return c;
    }

    private ItemBom item(Componente c, int porUnidade) {
        ItemBom i = new ItemBom();
        i.setProduto(produto);
        i.setComponente(c);
        i.setQuantidade(porUnidade);
        return i;
    }

    private void prepararBusca() {
        when(itemRepository.findByProdutoIdOrderById(1L)).thenReturn(itens);
        when(componenteRepository.buscarComBloqueio(any())).thenReturn(List.of(resistor, capacitor));
    }

    @Test
    void montarBaixaTodosOsItensERegistraUmaMovimentacaoBaixaBomPorItem() {
        prepararBusca();

        service.montar(produto, 10);

        assertEquals(80, resistor.getQuantidade());    // 100 - 2 x 10
        assertEquals(40, capacitor.getQuantidade());   // 50 - 1 x 10

        ArgumentCaptor<Movimentacao> captor = ArgumentCaptor.forClass(Movimentacao.class);
        verify(movimentacaoRepository, times(2)).save(captor.capture());
        Movimentacao primeira = captor.getAllValues().get(0);
        assertEquals(TipoMovimentacao.BAIXA_BOM, primeira.getTipo());
        assertEquals(OrigemMovimentacao.BOM, primeira.getOrigem());
        assertEquals(20, primeira.getQuantidade());
        assertEquals(100, primeira.getSaldoAnterior());
        assertEquals(80, primeira.getSaldoApos());
        assertEquals("Montagem de 10 unidade(s) de Placa X", primeira.getObservacao());
        Movimentacao segunda = captor.getAllValues().get(1);
        assertEquals(TipoMovimentacao.BAIXA_BOM, segunda.getTipo());
        assertEquals(50, segunda.getSaldoAnterior());
        assertEquals(40, segunda.getSaldoApos());
    }

    @Test
    void faltaDeEstoqueBloqueiaTudoEInformaOQueFalta() {
        prepararBusca();
        capacitor.setQuantidade(5);

        IllegalArgumentException erro = assertThrows(IllegalArgumentException.class, () -> service.montar(produto, 10));

        assertTrue(erro.getMessage().contains("Faltam"));
        assertTrue(erro.getMessage().contains("Capacitor 100nF (precisa de 10, há 5)"));
        // nada foi baixado, nem do componente que tinha estoque
        assertEquals(100, resistor.getQuantidade());
        assertEquals(5, capacitor.getQuantidade());
        verify(movimentacaoRepository, never()).save(any());
    }

    @Test
    void informaTodosOsComponentesQueFaltam() {
        prepararBusca();
        resistor.setQuantidade(10);
        capacitor.setQuantidade(5);

        IllegalArgumentException erro = assertThrows(IllegalArgumentException.class, () -> service.montar(produto, 10));

        assertTrue(erro.getMessage().contains("Resistor 10K (precisa de 20, há 10)"));
        assertTrue(erro.getMessage().contains("Capacitor 100nF (precisa de 10, há 5)"));
    }

    @Test
    void quantidadeDeUnidadesInvalidaERecusada() {
        assertThrows(IllegalArgumentException.class, () -> service.montar(produto, 0));
        assertThrows(IllegalArgumentException.class, () -> service.montar(produto, -2));
        assertThrows(IllegalArgumentException.class, () -> service.montar(produto, 1_000_001));
        verify(movimentacaoRepository, never()).save(any());
    }

    @Test
    void produtoSemItensNaoMonta() {
        when(itemRepository.findByProdutoIdOrderById(1L)).thenReturn(List.of());

        IllegalArgumentException erro = assertThrows(IllegalArgumentException.class, () -> service.montar(produto, 1));

        assertEquals("Cadastre os itens da BOM antes de montar.", erro.getMessage());
    }

    @Test
    void contaGrandeNaoEstouraEVirouFaltaDeEstoque() {
        prepararBusca();
        itens.get(0).setQuantidade(1_000_000);   // 1.000.000 x 5.000 = 5 bilhões (maior que int)

        IllegalArgumentException erro = assertThrows(IllegalArgumentException.class, () -> service.montar(produto, 5000));

        assertTrue(erro.getMessage().contains("Faltam"));
        assertEquals(100, resistor.getQuantidade());
    }
}
