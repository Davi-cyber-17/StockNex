package br.com.stocknex.componentes.service;

import br.com.stocknex.componentes.model.*;
import br.com.stocknex.componentes.repository.*;
import br.com.stocknex.componentes.service.AcaoLoteService.Resultado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

// Testa as ações em lote (sem banco de dados)
@ExtendWith(MockitoExtension.class)
class AcaoLoteServiceTest {

    @Mock private ComponenteRepository componenteRepository;
    @Mock private CategoriaRepository categoriaRepository;
    @Mock private GavetaRepository gavetaRepository;
    @Mock private ComponenteFornecedorRepository vinculoRepository;
    @Mock private ItemBomRepository bomRepository;
    @Mock private ItemInventarioRepository inventarioItemRepository;

    private AcaoLoteService service;
    private Componente c1, c2, c3, c4;

    @BeforeEach
    void preparar() {
        service = new AcaoLoteService(componenteRepository, categoriaRepository, gavetaRepository,
                vinculoRepository, bomRepository, inventarioItemRepository);
        c1 = componente(1L, "A-01");
        c2 = componente(2L, "A-02");
        c3 = componente(3L, "A-03");
        c4 = componente(4L, "A-04");
    }

    private Componente componente(Long id, String codigo) {
        Componente c = new Componente();
        c.setId(id);
        c.setCodigo(codigo);
        c.setNome("Componente " + codigo);
        c.setLocalizacao("Armário antigo");
        return c;
    }

    private Gaveta gaveta(String nome) {
        Setor setor = new Setor();
        setor.setNome("Setor A");
        Estante estante = new Estante();
        estante.setNome("Estante 01");
        estante.setSetor(setor);
        Prateleira prateleira = new Prateleira();
        prateleira.setNome("Prateleira 1");
        prateleira.setEstante(estante);
        Gaveta g = new Gaveta();
        g.setId(9L);
        g.setNome(nome);
        g.setPrateleira(prateleira);
        return g;
    }

    // ---------- seleção ----------

    @Test
    void selecaoVaziaERecusada() {
        assertThrows(IllegalArgumentException.class, () -> service.mudarCategoria(List.of(), 1L));
        assertThrows(IllegalArgumentException.class, () -> service.excluir(null));
    }

    @Test
    void maisDe500ItensERecusado() {
        List<Long> muitos = LongStream.rangeClosed(1, 501).boxed().toList();

        IllegalArgumentException erro = assertThrows(IllegalArgumentException.class, () -> service.excluir(muitos));

        assertTrue(erro.getMessage().contains("500"));
        verify(componenteRepository, never()).deleteAll(any(Iterable.class));
    }

    // ---------- mudar categoria ----------

    @Test
    void mudarCategoriaAlteraTodosOsSelecionados() {
        Categoria resistor = new Categoria();
        resistor.setId(5L);
        when(categoriaRepository.findById(5L)).thenReturn(Optional.of(resistor));
        when(componenteRepository.findAllById(any())).thenReturn(List.of(c1, c2));

        Resultado r = service.mudarCategoria(List.of(1L, 2L), 5L);

        assertEquals(2, r.alterados());
        assertTrue(r.bloqueados().isEmpty());
        assertSame(resistor, c1.getCategoria());
        assertSame(resistor, c2.getCategoria());
    }

    @Test
    void mudarCategoriaParaNenhumaRemoveACategoria() {
        c1.setCategoria(new Categoria());
        when(componenteRepository.findAllById(any())).thenReturn(List.of(c1));

        service.mudarCategoria(List.of(1L), null);

        assertNull(c1.getCategoria());
    }

    @Test
    void categoriaInexistenteNaoAlteraNada() {
        when(categoriaRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> service.mudarCategoria(List.of(1L), 99L));

        verify(componenteRepository, never()).saveAll(any());
    }

    @Test
    void idQueNaoExisteMaisApareceComoBloqueado() {
        when(componenteRepository.findAllById(any())).thenReturn(List.of(c1));

        Resultado r = service.mudarCategoria(List.of(1L, 99L), null);

        assertEquals(1, r.alterados());
        assertEquals(1, r.bloqueados().size());
        assertTrue(r.bloqueados().get(0).motivo().contains("não foi encontrado"));
    }

    // ---------- mudar local ----------

    @Test
    void mudarLocalComGavetaGravaAGavetaEOCaminho() {
        Gaveta g = gaveta("Gaveta 15");
        when(gavetaRepository.findById(9L)).thenReturn(Optional.of(g));
        when(componenteRepository.findAllById(any())).thenReturn(List.of(c1, c2));

        Resultado r = service.mudarLocal(List.of(1L, 2L), 9L, "texto ignorado");

        assertEquals(2, r.alterados());
        assertSame(g, c1.getGaveta());
        assertEquals("Setor A / Estante 01 / Prateleira 1 / Gaveta 15", c1.getLocalizacao());
        assertEquals("Setor A / Estante 01 / Prateleira 1 / Gaveta 15", c2.getLocalizacao());
    }

    @Test
    void mudarLocalSoComTextoRemoveAGaveta() {
        c1.setGaveta(gaveta("Gaveta 1"));
        when(componenteRepository.findAllById(any())).thenReturn(List.of(c1));

        service.mudarLocal(List.of(1L), null, "  Caixa 7  ");

        assertNull(c1.getGaveta());
        assertEquals("Caixa 7", c1.getLocalizacao());
    }

    @Test
    void mudarLocalExigeGavetaOuTexto() {
        assertThrows(IllegalArgumentException.class, () -> service.mudarLocal(List.of(1L), null, "   "));
        verify(componenteRepository, never()).saveAll(any());
    }

    @Test
    void localizacaoComMaisDe150CaracteresEBloqueadaSemAlterarNada() {
        String longo = "x".repeat(151);

        IllegalArgumentException erro = assertThrows(IllegalArgumentException.class,
                () -> service.mudarLocal(List.of(1L), null, longo));

        assertTrue(erro.getMessage().contains("150"));
        assertEquals("Armário antigo", c1.getLocalizacao());
        verify(componenteRepository, never()).saveAll(any());
    }

    // ---------- excluir ----------

    @Test
    void excluirBloqueiaQuemTemVinculoEExcluiOsLivres() {
        when(componenteRepository.findAllById(any())).thenReturn(List.of(c1, c2, c3, c4));
        when(vinculoRepository.idsComVinculo(any())).thenReturn(List.of(1L));
        when(bomRepository.idsComItens(any())).thenReturn(List.of(2L));
        when(inventarioItemRepository.idsEmInventario(any(), eq(StatusInventario.EM_CONTAGEM))).thenReturn(List.of(3L));

        Resultado r = service.excluir(List.of(1L, 2L, 3L, 4L));

        assertEquals(1, r.alterados());
        assertEquals(3, r.bloqueados().size());
        assertTrue(r.bloqueados().get(0).motivo().contains("fornecedor"));
        assertTrue(r.bloqueados().get(1).motivo().contains("BOM"));
        assertTrue(r.bloqueados().get(2).motivo().contains("inventário em contagem"));

        ArgumentCaptor<Iterable<Componente>> captor = ArgumentCaptor.forClass(Iterable.class);
        verify(componenteRepository).deleteAll(captor.capture());
        List<Componente> apagados = new ArrayList<>();
        captor.getValue().forEach(apagados::add);
        assertEquals(List.of(c4), apagados);
    }

    @Test
    void componenteComMaisDeUmMotivoMostraTodos() {
        when(componenteRepository.findAllById(any())).thenReturn(List.of(c1));
        when(vinculoRepository.idsComVinculo(any())).thenReturn(List.of(1L));
        when(bomRepository.idsComItens(any())).thenReturn(List.of(1L));

        Resultado r = service.excluir(List.of(1L));

        assertEquals(0, r.alterados());
        String motivo = r.bloqueados().get(0).motivo();
        assertTrue(motivo.contains("fornecedor") && motivo.contains("BOM"));
    }

    @Test
    void previaDaExclusaoNaoApagaNada() {
        when(componenteRepository.findAllById(any())).thenReturn(List.of(c1, c2));
        when(vinculoRepository.idsComVinculo(any())).thenReturn(List.of(2L));

        assertEquals(1, service.bloqueiosDaExclusao(List.of(1L, 2L)).size());

        verify(componenteRepository, never()).deleteAll(any(Iterable.class));
    }
}
