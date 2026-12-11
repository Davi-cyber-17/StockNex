package br.com.stocknex.componentes.controller;

import br.com.stocknex.componentes.model.Categoria;
import br.com.stocknex.componentes.repository.CategoriaRepository;
import br.com.stocknex.componentes.repository.ComponenteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.ui.ExtendedModelMap;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.BindingResult;
import org.springframework.web.servlet.mvc.support.RedirectAttributesModelMap;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

// Testes simples do controller de categorias, sem banco de dados
@ExtendWith(MockitoExtension.class)
class CategoriaControllerTest {

    @Mock
    private CategoriaRepository repository;
    @Mock
    private ComponenteRepository componenteRepository;

    private CategoriaController controller;
    private RedirectAttributesModelMap redirect;

    @BeforeEach
    void preparar() {
        controller = new CategoriaController(repository, componenteRepository);
        redirect = new RedirectAttributesModelMap();
    }

    @Test
    void excluirCategoriaEmUsoEBloqueado() {
        when(repository.existsById(1L)).thenReturn(true);
        when(componenteRepository.countByCategoriaId(1L)).thenReturn(3L);

        String destino = controller.excluir(1L, redirect);

        assertEquals("redirect:/categorias", destino);
        verify(repository, never()).deleteById(any());
        String erro = (String) redirect.getFlashAttributes().get("erro");
        assertNotNull(erro);
        assertTrue(erro.contains("3 componente(s)"));
    }

    @Test
    void excluirCategoriaSemComponentesFunciona() {
        when(repository.existsById(2L)).thenReturn(true);
        when(componenteRepository.countByCategoriaId(2L)).thenReturn(0L);

        controller.excluir(2L, redirect);

        verify(repository).deleteById(2L);
        assertEquals("Categoria excluída.", redirect.getFlashAttributes().get("sucesso"));
    }

    @Test
    void nomeDuplicadoVoltaParaOFormularioComErro() {
        Categoria nova = new Categoria();
        nova.setNome("  Resistor ");
        BindingResult result = new BeanPropertyBindingResult(nova, "categoria");
        when(repository.existsByNomeIgnoreCase("Resistor")).thenReturn(true);

        String destino = controller.salvar(nova, result, new ExtendedModelMap(), redirect);

        assertEquals("categorias/formulario", destino);
        assertTrue(result.hasFieldErrors("nome"));
        assertEquals("Já existe uma categoria com este nome.", result.getFieldError("nome").getDefaultMessage());
        verify(repository, never()).save(any());
    }

    @Test
    void nomeNovoEGravadoSemEspacosSobrando() {
        Categoria nova = new Categoria();
        nova.setNome("  Capacitor ");
        BindingResult result = new BeanPropertyBindingResult(nova, "categoria");
        when(repository.existsByNomeIgnoreCase("Capacitor")).thenReturn(false);

        String destino = controller.salvar(nova, result, new ExtendedModelMap(), redirect);

        assertEquals("redirect:/categorias", destino);
        verify(repository).save(nova);
        assertEquals("Capacitor", nova.getNome());
    }
}