package br.com.stocknex.componentes.service;

import br.com.stocknex.componentes.model.Componente;
import br.com.stocknex.componentes.model.ItemBom;
import br.com.stocknex.componentes.repository.ComponenteRepository;
import br.com.stocknex.componentes.repository.ItemBomRepository;
import br.com.stocknex.componentes.repository.ProdutoRepository;
import br.com.stocknex.componentes.service.BomService.Calculo;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// Testa o cálculo de montagem e as regras dos itens da BOM (sem banco de dados)
@ExtendWith(MockitoExtension.class)
class BomServiceTest {

    @Mock private ProdutoRepository produtoRepository;
    @Mock private ComponenteRepository componenteRepository;
    @Mock private ItemBomRepository itemRepository;

    private BomService service;

    @BeforeEach
    void preparar() {
        service = new BomService(produtoRepository, componenteRepository, itemRepository);
    }

    private ItemBom item(String codigo, int estoque, int porUnidade) {
        Componente c = new Componente();
        c.setCodigo(codigo);
        c.setNome("Componente " + codigo);
        c.setQuantidade(estoque);
        ItemBom i = new ItemBom();
        i.setComponente(c);
        i.setQuantidade(porUnidade);
        return i;
    }

    @Test
    void limitanteEOItemQueDaOMenorQuantidade() {
        ItemBom a = item("A", 100, 2);   // 50 unidades
        ItemBom b = item("B", 9, 3);     // 3 unidades  <- limitante
        ItemBom c = item("C", 40, 1);    // 40 unidades

        Calculo calculo = service.calcular(List.of(a, b, c));

        assertEquals(3, calculo.unidadesPossiveis());
        assertEquals("B", calculo.limitante().getCodigo());
        assertTrue(calculo.itens().get(1).limitante());
        assertFalse(calculo.itens().get(0).limitante());
        assertFalse(calculo.itens().get(2).limitante());
    }

    @Test
    void divisaoEInteiraEArredondadaParaBaixo() {
        Calculo calculo = service.calcular(List.of(item("A", 7, 2)));

        assertEquals(3, calculo.unidadesPossiveis());
    }

    @Test
    void empateNoLimitanteVaiParaOPrimeiroDaLista() {
        Calculo calculo = service.calcular(List.of(item("A", 10, 5), item("B", 4, 2)));   // os dois dão 2

        assertEquals(2, calculo.unidadesPossiveis());
        assertEquals("A", calculo.limitante().getCodigo());
    }

    @Test
    void componenteSemEstoqueDaZeroUnidades() {
        Calculo calculo = service.calcular(List.of(item("A", 100, 1), item("B", 0, 1)));

        assertEquals(0, calculo.unidadesPossiveis());
        assertEquals("B", calculo.limitante().getCodigo());
    }

    @Test
    void produtoSemItensNaoCalcula() {
        Calculo calculo = service.calcular(List.of());

        assertFalse(calculo.temItens());
        assertEquals(0, calculo.unidadesPossiveis());
        assertNull(calculo.limitante());
    }

    @Test
    void quantidadeZeroOuNegativaNaBomERecusada() {
        assertThrows(IllegalArgumentException.class, () -> service.adicionarItem(1L, 2L, 0));
        assertThrows(IllegalArgumentException.class, () -> service.adicionarItem(1L, 2L, -3));
        assertThrows(IllegalArgumentException.class, () -> service.adicionarItem(1L, 2L, null));
        verify(itemRepository, never()).save(any());
    }

    @Test
    void mesmoComponenteNaoPodeRepetirNoProduto() {
        when(produtoRepository.findById(1L)).thenReturn(java.util.Optional.of(new br.com.stocknex.componentes.model.Produto()));
        when(componenteRepository.findById(2L)).thenReturn(java.util.Optional.of(new Componente()));
        when(itemRepository.existsByProdutoIdAndComponenteId(1L, 2L)).thenReturn(true);

        IllegalArgumentException erro = assertThrows(IllegalArgumentException.class,
                () -> service.adicionarItem(1L, 2L, 5));

        assertEquals("Este componente já está na BOM deste produto.", erro.getMessage());
        verify(itemRepository, never()).save(any());
    }
}
