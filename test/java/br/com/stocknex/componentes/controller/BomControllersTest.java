package br.com.stocknex.componentes.controller;

import br.com.stocknex.componentes.repository.*;
import br.com.stocknex.componentes.service.BomService;
import br.com.stocknex.componentes.service.MontagemService;
import br.com.stocknex.componentes.service.MovimentacaoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// Exclusões bloqueadas por causa da BOM (produto com itens e componente usado em BOM), sem banco de dados
@ExtendWith(MockitoExtension.class)
class BomControllersTest {

    @Mock private ProdutoRepository produtoRepository;
    @Mock private ItemBomRepository itemRepository;
    @Mock private ComponenteRepository componenteRepository;
    @Mock private BomService bomService;
    @Mock private MontagemService montagemService;
    @Mock private MovimentacaoService movimentacaoService;
    @Mock private CategoriaRepository categoriaRepository;
    @Mock private GavetaRepository gavetaRepository;
    @Mock private ComponenteFornecedorRepository vinculoRepository;
    @Mock private FornecedorRepository fornecedorRepository;
    @Mock private ItemInventarioRepository inventarioItemRepository;

    private RedirectAttributesModelMap redirect;

    @BeforeEach
    void preparar() {
        redirect = new RedirectAttributesModelMap();
    }

    private String erro() {
        return (String) redirect.getFlashAttributes().get("erro");
    }

    @Test
    void produtoComItensNaBomNaoPodeSerExcluido() {
        when(produtoRepository.existsById(1L)).thenReturn(true);
        when(itemRepository.countByProdutoId(1L)).thenReturn(4L);

        new ProdutoController(produtoRepository, itemRepository, componenteRepository, bomService, montagemService)
                .excluir(1L, redirect);

        verify(produtoRepository, never()).deleteById(any());
        assertTrue(erro().contains("4 item(ns)"));
    }

    @Test
    void produtoSemItensPodeSerExcluido() {
        when(produtoRepository.existsById(1L)).thenReturn(true);
        when(itemRepository.countByProdutoId(1L)).thenReturn(0L);

        new ProdutoController(produtoRepository, itemRepository, componenteRepository, bomService, montagemService)
                .excluir(1L, redirect);

        verify(produtoRepository).deleteById(1L);
    }

    @Test
    void componenteUsadoEmBomNaoPodeSerExcluido() {
        when(componenteRepository.existsById(1L)).thenReturn(true);
        when(vinculoRepository.countByComponenteId(1L)).thenReturn(0L);
        when(itemRepository.countByComponenteId(1L)).thenReturn(2L);

        new ComponenteController(componenteRepository, movimentacaoService, categoriaRepository, gavetaRepository,
                vinculoRepository, fornecedorRepository, itemRepository, inventarioItemRepository).excluir(1L, redirect);

        verify(componenteRepository, never()).deleteById(any());
        assertTrue(erro().contains("BOM de 2 produto(s)"));
    }

    @Test
    void montagemComErroVoltaParaATelaDaBomComAMensagem() {
        when(produtoRepository.findById(1L)).thenReturn(java.util.Optional.of(new br.com.stocknex.componentes.model.Produto()));
        doThrow(new IllegalArgumentException("Estoque insuficiente. Faltam: X.")).when(montagemService).montar(any(), eq(5));

        String destino = new ProdutoController(produtoRepository, itemRepository, componenteRepository, bomService,
                montagemService).montar(1L, "5", redirect);

        assertEquals("redirect:/produtos/1", destino);
        assertEquals("Estoque insuficiente. Faltam: X.", erro());
    }

    @Test
    void unidadesComTextoViramMensagemEmVezDeErro() {
        when(produtoRepository.findById(1L)).thenReturn(java.util.Optional.of(new br.com.stocknex.componentes.model.Produto()));

        new ProdutoController(produtoRepository, itemRepository, componenteRepository, bomService, montagemService)
                .montar(1L, "abc", redirect);

        verify(montagemService, never()).montar(any(), anyInt());
        assertTrue(erro().contains("número inteiro"));
    }
}