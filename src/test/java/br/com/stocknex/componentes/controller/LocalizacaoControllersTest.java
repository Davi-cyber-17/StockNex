package br.com.stocknex.componentes.controller;

import br.com.stocknex.componentes.model.Estante;
import br.com.stocknex.componentes.model.Setor;
import br.com.stocknex.componentes.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

// Testes simples das regras da localização estruturada, sem banco de dados
@ExtendWith(MockitoExtension.class)
class LocalizacaoControllersTest {

    @Mock private SetorRepository setorRepository;
    @Mock private EstanteRepository estanteRepository;
    @Mock private PrateleiraRepository prateleiraRepository;
    @Mock private GavetaRepository gavetaRepository;
    @Mock private ComponenteRepository componenteRepository;

    private RedirectAttributesModelMap redirect;

    @BeforeEach
    void preparar() {
        redirect = new RedirectAttributesModelMap();
    }

    private String erro() {
        return (String) redirect.getFlashAttributes().get("erro");
    }

    // ---------- exclusão bloqueada em cada nível ----------

    @Test
    void setorComEstantesNaoPodeSerExcluido() {
        when(setorRepository.existsById(1L)).thenReturn(true);
        when(estanteRepository.countBySetorId(1L)).thenReturn(2L);

        new SetorController(setorRepository, estanteRepository).excluir(1L, redirect);

        verify(setorRepository, never()).deleteById(any());
        assertTrue(erro().contains("2 estante(s)"));
    }

    @Test
    void estanteComPrateleirasNaoPodeSerExcluida() {
        when(estanteRepository.existsById(1L)).thenReturn(true);
        when(prateleiraRepository.countByEstanteId(1L)).thenReturn(3L);

        new EstanteController(estanteRepository, setorRepository, prateleiraRepository).excluir(1L, redirect);

        verify(estanteRepository, never()).deleteById(any());
        assertTrue(erro().contains("3 prateleira(s)"));
    }

    @Test
    void prateleiraComGavetasNaoPodeSerExcluida() {
        when(prateleiraRepository.existsById(1L)).thenReturn(true);
        when(gavetaRepository.countByPrateleiraId(1L)).thenReturn(4L);

        new PrateleiraController(prateleiraRepository, estanteRepository, gavetaRepository).excluir(1L, redirect);

        verify(prateleiraRepository, never()).deleteById(any());
        assertTrue(erro().contains("4 gaveta(s)"));
    }

    @Test
    void gavetaComComponentesNaoPodeSerExcluida() {
        when(gavetaRepository.existsById(1L)).thenReturn(true);
        when(componenteRepository.countByGavetaId(1L)).thenReturn(5L);

        new GavetaController(gavetaRepository, prateleiraRepository, componenteRepository).excluir(1L, redirect);

        verify(gavetaRepository, never()).deleteById(any());
        assertTrue(erro().contains("5 componente(s)"));
    }

    @Test
    void gavetaVaziaPodeSerExcluida() {
        when(gavetaRepository.existsById(1L)).thenReturn(true);
        when(componenteRepository.countByGavetaId(1L)).thenReturn(0L);

        new GavetaController(gavetaRepository, prateleiraRepository, componenteRepository).excluir(1L, redirect);

        verify(gavetaRepository).deleteById(1L);
        assertEquals("Gaveta excluída.", redirect.getFlashAttributes().get("sucesso"));
    }

    // ---------- validações ao salvar ----------

    @Test
    void estanteExigeSetor() {
        Estante estante = new Estante();
        estante.setNome("Estante 01");
        BindingResult result = new BeanPropertyBindingResult(estante, "estante");

        String destino = new EstanteController(estanteRepository, setorRepository, prateleiraRepository)
                .salvar(estante, result, null, new ExtendedModelMap(), redirect);

        assertEquals("estantes/formulario", destino);
        assertEquals("Escolha o setor.", result.getFieldError("setor").getDefaultMessage());
        verify(estanteRepository, never()).save(any());
    }

    @Test
    void estanteNaoPodeRepetirNomeNoMesmoSetor() {
        Setor setor = new Setor();
        setor.setId(1L);
        Estante estante = new Estante();
        estante.setNome(" Estante 01 ");
        BindingResult result = new BeanPropertyBindingResult(estante, "estante");
        when(setorRepository.findById(1L)).thenReturn(Optional.of(setor));
        when(estanteRepository.existsBySetorIdAndNomeIgnoreCase(1L, "Estante 01")).thenReturn(true);

        String destino = new EstanteController(estanteRepository, setorRepository, prateleiraRepository)
                .salvar(estante, result, 1L, new ExtendedModelMap(), redirect);

        assertEquals("estantes/formulario", destino);
        assertEquals("Já existe uma estante com este nome neste setor.", result.getFieldError("nome").getDefaultMessage());
        verify(estanteRepository, never()).save(any());
    }

    @Test
    void estanteValidaEGravada() {
        Setor setor = new Setor();
        setor.setId(1L);
        Estante estante = new Estante();
        estante.setNome("Estante 02");
        BindingResult result = new BeanPropertyBindingResult(estante, "estante");
        when(setorRepository.findById(1L)).thenReturn(Optional.of(setor));
        when(estanteRepository.existsBySetorIdAndNomeIgnoreCase(1L, "Estante 02")).thenReturn(false);

        String destino = new EstanteController(estanteRepository, setorRepository, prateleiraRepository)
                .salvar(estante, result, 1L, new ExtendedModelMap(), redirect);

        assertEquals("redirect:/estantes", destino);
        verify(estanteRepository).save(estante);
        assertSame(setor, estante.getSetor());
    }
}