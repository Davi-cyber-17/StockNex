package br.com.stocknex.componentes.controller;

import br.com.stocknex.componentes.repository.*;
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

// Exclusões bloqueadas quando há vínculos (fornecedor e componente), sem banco de dados
@ExtendWith(MockitoExtension.class)
class FornecedorControllersTest {

    @Mock private FornecedorRepository fornecedorRepository;
    @Mock private ComponenteFornecedorRepository vinculoRepository;
    @Mock private ComponenteRepository componenteRepository;
    @Mock private MovimentacaoService movimentacaoService;
    @Mock private CategoriaRepository categoriaRepository;
    @Mock private GavetaRepository gavetaRepository;
    @Mock private ItemBomRepository bomRepository;
    @Mock private ItemInventarioRepository inventarioItemRepository;

    private RedirectAttributesModelMap redirect;

    @BeforeEach
    void preparar() {
        redirect = new RedirectAttributesModelMap();
    }

    private ComponenteController componenteController() {
        return new ComponenteController(componenteRepository, movimentacaoService, categoriaRepository,
                gavetaRepository, vinculoRepository, fornecedorRepository, bomRepository, inventarioItemRepository);
    }

    @Test
    void fornecedorComComponentesNaoPodeSerExcluido() {
        when(fornecedorRepository.existsById(1L)).thenReturn(true);
        when(vinculoRepository.countByFornecedorId(1L)).thenReturn(3L);

        new FornecedorController(fornecedorRepository, vinculoRepository).excluir(1L, redirect);

        verify(fornecedorRepository, never()).deleteById(any());
        assertTrue(((String) redirect.getFlashAttributes().get("erro")).contains("3 componente(s)"));
    }

    @Test
    void componenteComFornecedoresNaoPodeSerExcluido() {
        when(componenteRepository.existsById(1L)).thenReturn(true);
        when(vinculoRepository.countByComponenteId(1L)).thenReturn(2L);

        String destino = componenteController().excluir(1L, redirect);

        assertEquals("redirect:/componentes", destino);
        verify(componenteRepository, never()).deleteById(any());
        assertTrue(((String) redirect.getFlashAttributes().get("erro")).contains("2 fornecedor(es)"));
    }

    @Test
    void componenteSemFornecedoresContinuaSendoExcluido() {
        when(componenteRepository.existsById(1L)).thenReturn(true);
        when(vinculoRepository.countByComponenteId(1L)).thenReturn(0L);

        componenteController().excluir(1L, redirect);

        verify(componenteRepository).deleteById(1L);
        assertEquals("Componente excluído.", redirect.getFlashAttributes().get("sucesso"));
    }
}