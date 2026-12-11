package br.com.stocknex.componentes.controller;

import br.com.stocknex.componentes.model.Categoria;
import br.com.stocknex.componentes.model.Componente;
import br.com.stocknex.componentes.repository.*;
import br.com.stocknex.componentes.service.AcaoLoteService;
import br.com.stocknex.componentes.service.AcaoLoteService.Resultado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// Fluxo das ações em lote nas telas (usa o AcaoLoteService de verdade; só os repositórios são simulados)
@ExtendWith(MockitoExtension.class)
class ComponenteLoteControllerTest {

    @Mock private ComponenteRepository componenteRepository;
    @Mock private CategoriaRepository categoriaRepository;
    @Mock private GavetaRepository gavetaRepository;
    @Mock private ComponenteFornecedorRepository vinculoRepository;
    @Mock private ItemBomRepository bomRepository;
    @Mock private ItemInventarioRepository inventarioItemRepository;

    private ComponenteLoteController controller;
    private RedirectAttributesModelMap redirect;
    private ExtendedModelMap model;
    private Componente c1;

    @BeforeEach
    void preparar() {
        AcaoLoteService service = new AcaoLoteService(componenteRepository, categoriaRepository, gavetaRepository,
                vinculoRepository, bomRepository, inventarioItemRepository);
        controller = new ComponenteLoteController(service, categoriaRepository, gavetaRepository);
        redirect = new RedirectAttributesModelMap();
        model = new ExtendedModelMap();
        c1 = new Componente();
        c1.setId(1L);
        c1.setCodigo("A-01");
        c1.setNome("Resistor");
    }

    @Test
    void confirmarSemSelecaoVoltaParaAListaComMensagem() {
        String destino = controller.confirmar(null, "excluir", model, redirect);

        assertEquals("redirect:/componentes", destino);
        assertEquals("Selecione pelo menos um componente.", redirect.getFlashAttributes().get("erro"));
    }

    @Test
    void acaoInvalidaEmConfirmarVoltaParaALista() {
        String destino = controller.confirmar(List.of(1L), "apagar-tudo", model, redirect);

        assertEquals("redirect:/componentes", destino);
        assertNotNull(redirect.getFlashAttributes().get("erro"));
    }

    @Test
    void confirmarMostraAPaginaDeConfirmacaoComOsComponentes() {
        when(componenteRepository.findAllById(any())).thenReturn(List.of(c1));
        when(categoriaRepository.findAllByOrderByNomeAsc()).thenReturn(List.of(new Categoria()));

        String destino = controller.confirmar(List.of(1L), "categoria", model, redirect);

        assertEquals("componentes/lote-confirmacao", destino);
        assertEquals(1, ((List<?>) model.get("componentes")).size());
    }

    @Test
    void categoriaNaoEscolhidaVoltaParaAConfirmacaoMantendoASelecao() {
        when(componenteRepository.findAllById(any())).thenReturn(List.of(c1));
        when(categoriaRepository.findAllByOrderByNomeAsc()).thenReturn(List.of());

        String destino = controller.executar(List.of(1L), "categoria", null, null, null, model, redirect);

        assertEquals("componentes/lote-confirmacao", destino);
        assertEquals("Escolha a nova categoria.", model.get("erro"));
        verify(componenteRepository, never()).saveAll(any());
    }

    @Test
    void categoriaZeroRemoveACategoriaEGuardaOResumoParaALista() {
        c1.setCategoria(new Categoria());
        when(componenteRepository.findAllById(any())).thenReturn(List.of(c1));

        String destino = controller.executar(List.of(1L), "categoria", 0L, null, null, model, redirect);

        assertEquals("redirect:/componentes", destino);
        assertNull(c1.getCategoria());
        Resultado resultado = (Resultado) redirect.getFlashAttributes().get("resultadoLote");
        assertEquals(1, resultado.alterados());
    }

    @Test
    void exclusaoParcialGuardaOsBloqueadosNoResumo() {
        Componente c2 = new Componente();
        c2.setId(2L);
        c2.setCodigo("A-02");
        c2.setNome("Capacitor");
        when(componenteRepository.findAllById(any())).thenReturn(List.of(c1, c2));
        when(vinculoRepository.idsComVinculo(any())).thenReturn(List.of(2L));

        controller.executar(List.of(1L, 2L), "excluir", null, null, null, model, redirect);

        Resultado resultado = (Resultado) redirect.getFlashAttributes().get("resultadoLote");
        assertEquals(1, resultado.alterados());
        assertEquals(1, resultado.bloqueados().size());
        assertEquals("A-02", resultado.bloqueados().get(0).codigo());
        verify(componenteRepository).deleteAll(any(Iterable.class));
    }
}
