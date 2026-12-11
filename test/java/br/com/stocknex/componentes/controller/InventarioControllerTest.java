package br.com.stocknex.componentes.controller;

import br.com.stocknex.componentes.model.StatusInventario;
import br.com.stocknex.componentes.repository.*;
import br.com.stocknex.componentes.service.InventarioService;
import br.com.stocknex.componentes.service.MovimentacaoService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.Mockito.*;

// Contagem digitada na tela e exclusão de componente em inventário em contagem (sem banco de dados)
@ExtendWith(MockitoExtension.class)
class InventarioControllerTest {

    @Mock private InventarioService service;
    @Mock private InventarioRepository repository;
    @Mock private ItemInventarioRepository itemRepository;
    @Mock private SetorRepository setorRepository;
    @Mock private CategoriaRepository categoriaRepository;
    @Mock private ComponenteRepository componenteRepository;
    @Mock private MovimentacaoService movimentacaoService;
    @Mock private GavetaRepository gavetaRepository;
    @Mock private ComponenteFornecedorRepository vinculoRepository;
    @Mock private FornecedorRepository fornecedorRepository;
    @Mock private ItemBomRepository bomRepository;

    private RedirectAttributesModelMap redirect;

    @BeforeEach
    void preparar() {
        redirect = new RedirectAttributesModelMap();
    }

    private InventarioController controller() {
        return new InventarioController(service, repository, itemRepository, setorRepository, categoriaRepository);
    }

    @Test
    void contagemComTextoViraMensagemENaoChamaOServico() {
        String destino = controller().salvarContagem(1L, Map.of("contagem_5", "abc"), redirect);

        assertEquals("redirect:/inventarios/1", destino);
        assertTrue(((String) redirect.getFlashAttributes().get("erro")).contains("número inteiro"));
        verify(service, never()).registrarContagens(any(), anyMap());
    }

    @Test
    void contagemValidaVaiParaOServicoEPodeIrParaAsDivergencias() {
        String destino = controller().salvarContagem(1L, Map.of("contagem_5", "12", "contagem_6", "", "ir", "divergencias"),
                redirect);

        assertEquals("redirect:/inventarios/1/divergencias", destino);
        verify(service).registrarContagens(eq(1L), anyMap());
    }

    @Test
    void componenteEmInventarioEmContagemNaoPodeSerExcluido() {
        when(componenteRepository.existsById(1L)).thenReturn(true);
        when(itemRepository.existsByComponenteIdAndInventarioStatus(1L, StatusInventario.EM_CONTAGEM)).thenReturn(true);

        new ComponenteController(componenteRepository, movimentacaoService, categoriaRepository, gavetaRepository,
                vinculoRepository, fornecedorRepository, bomRepository, itemRepository).excluir(1L, redirect);

        verify(componenteRepository, never()).deleteById(any());
        assertTrue(((String) redirect.getFlashAttributes().get("erro")).contains("inventário em contagem"));
    }
}
