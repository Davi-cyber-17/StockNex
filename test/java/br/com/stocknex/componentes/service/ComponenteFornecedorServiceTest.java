package br.com.stocknex.componentes.service;

import br.com.stocknex.componentes.model.Componente;
import br.com.stocknex.componentes.model.ComponenteFornecedor;
import br.com.stocknex.componentes.model.Fornecedor;
import br.com.stocknex.componentes.repository.ComponenteFornecedorRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// Testa as regras dos vínculos componente x fornecedor (sem banco de dados)
@ExtendWith(MockitoExtension.class)
class ComponenteFornecedorServiceTest {

    @Mock
    private ComponenteFornecedorRepository repository;
    @InjectMocks
    private ComponenteFornecedorService service;

    private Componente componente;

    @BeforeEach
    void preparar() {
        componente = new Componente();
        componente.setId(1L);
    }

    private ComponenteFornecedor vinculo(Long id, long fornecedorId, boolean preferencial) {
        Fornecedor f = new Fornecedor();
        f.setId(fornecedorId);
        ComponenteFornecedor v = new ComponenteFornecedor();
        v.setId(id);
        v.setComponente(componente);
        v.setFornecedor(f);
        v.setPreferencial(preferencial);
        return v;
    }

    @Test
    void primeiroVinculoNasceComoPreferencial() {
        ComponenteFornecedor novo = vinculo(null, 10, false);
        when(repository.existsByComponenteIdAndFornecedorId(1L, 10L)).thenReturn(false);
        when(repository.listarPorComponente(1L)).thenReturn(new ArrayList<>());

        service.vincular(novo);

        assertTrue(novo.isPreferencial());
        verify(repository).save(novo);
    }

    @Test
    void novoPreferencialDesmarcaOAnterior() {
        ComponenteFornecedor antigo = vinculo(5L, 10, true);
        ComponenteFornecedor novo = vinculo(null, 11, true);
        when(repository.existsByComponenteIdAndFornecedorId(1L, 11L)).thenReturn(false);
        when(repository.listarPorComponente(1L)).thenReturn(List.of(antigo));

        service.vincular(novo);

        assertFalse(antigo.isPreferencial());
        assertTrue(novo.isPreferencial());
    }

    @Test
    void vinculoNaoPreferencialNaoMexeNoPreferencialAtual() {
        ComponenteFornecedor antigo = vinculo(5L, 10, true);
        ComponenteFornecedor novo = vinculo(null, 11, false);
        when(repository.existsByComponenteIdAndFornecedorId(1L, 11L)).thenReturn(false);
        when(repository.listarPorComponente(1L)).thenReturn(List.of(antigo));

        service.vincular(novo);

        assertTrue(antigo.isPreferencial());
        assertFalse(novo.isPreferencial());
    }

    @Test
    void fornecedorDuplicadoNoMesmoComponenteERecusado() {
        when(repository.existsByComponenteIdAndFornecedorId(1L, 10L)).thenReturn(true);

        IllegalArgumentException erro = assertThrows(IllegalArgumentException.class,
                () -> service.vincular(vinculo(null, 10, false)));

        assertEquals("Este fornecedor já está vinculado a este componente.", erro.getMessage());
        verify(repository, never()).save(any());
    }

    @Test
    void precoEPrazoNegativosSaoRecusados() {
        ComponenteFornecedor precoNegativo = vinculo(null, 10, false);
        precoNegativo.setPreco(new BigDecimal("-1"));
        assertThrows(IllegalArgumentException.class, () -> service.vincular(precoNegativo));

        ComponenteFornecedor prazoNegativo = vinculo(null, 10, false);
        prazoNegativo.setPrazoEntregaDias(-3);
        assertThrows(IllegalArgumentException.class, () -> service.vincular(prazoNegativo));

        verify(repository, never()).save(any());
    }

    @Test
    void linkSemHttpERecusado() {
        ComponenteFornecedor v = vinculo(null, 10, false);
        v.setLinkCompra("www.loja.com/produto");

        IllegalArgumentException erro = assertThrows(IllegalArgumentException.class, () -> service.vincular(v));

        assertTrue(erro.getMessage().contains("http://"));
        verify(repository, never()).save(any());
    }

    @Test
    void tornarPreferencialTrocaOPreferencialDoComponente() {
        ComponenteFornecedor a = vinculo(5L, 10, true);
        ComponenteFornecedor b = vinculo(6L, 11, false);
        when(repository.findById(6L)).thenReturn(Optional.of(b));
        when(repository.listarPorComponente(1L)).thenReturn(List.of(a, b));

        service.tornarPreferencial(1L, 6L);

        assertFalse(a.isPreferencial());
        assertTrue(b.isPreferencial());
    }

    @Test
    void vinculoDeOutroComponenteNaoPodeSerAlterado() {
        ComponenteFornecedor v = vinculo(6L, 11, false);
        when(repository.findById(6L)).thenReturn(Optional.of(v));

        assertThrows(IllegalArgumentException.class, () -> service.tornarPreferencial(99L, 6L));
        assertThrows(IllegalArgumentException.class, () -> service.remover(99L, 6L));
        verify(repository, never()).delete(any());
    }

    @Test
    void removerOPreferencialNaoPromoveOutroSozinho() {
        ComponenteFornecedor a = vinculo(5L, 10, true);
        ComponenteFornecedor b = vinculo(6L, 11, false);
        when(repository.findById(5L)).thenReturn(Optional.of(a));

        service.remover(1L, 5L);

        verify(repository).delete(a);
        assertFalse(b.isPreferencial());
    }
}