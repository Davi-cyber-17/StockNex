package br.com.stocknex.componentes.service;

import br.com.stocknex.componentes.model.Componente;
import br.com.stocknex.componentes.model.Movimentacao;
import br.com.stocknex.componentes.model.OrigemMovimentacao;
import br.com.stocknex.componentes.model.TipoMovimentacao;
import br.com.stocknex.componentes.repository.ComponenteRepository;
import br.com.stocknex.componentes.repository.MovimentacaoRepository;
import br.com.stocknex.componentes.service.LeitorService.ComponenteLeitor;
import br.com.stocknex.componentes.service.LeitorService.Resultado;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// Testa o leitor de código usando o MovimentacaoService de verdade (só os repositórios são simulados)
@ExtendWith(MockitoExtension.class)
class LeitorServiceTest {

    @Mock private ComponenteRepository componenteRepository;
    @Mock private MovimentacaoRepository movimentacaoRepository;

    private LeitorService service;
    private Componente resistor;

    @BeforeEach
    void preparar() {
        service = new LeitorService(componenteRepository, new MovimentacaoService(movimentacaoRepository, componenteRepository));
        resistor = new Componente();
        resistor.setId(7L);
        resistor.setCodigo("R-001");
        resistor.setNome("Resistor 10K");
        resistor.setLocalizacao("Gaveta 3");
        resistor.setQuantidade(10);
        resistor.setEstoqueMinimo(5);
        resistor.setEstoqueMaximo(50);
    }

    // ---------- identificar o componente ----------

    @Test
    void codigoDeBarrasEncontraPeloCodigo() {
        when(componenteRepository.findByCodigoIgnoreCase("R-001")).thenReturn(Optional.of(resistor));

        ComponenteLeitor achado = service.buscar("  R-001 ").orElseThrow();

        assertEquals(7L, achado.id());
        assertEquals("Resistor 10K", achado.nome());
        assertEquals(10, achado.quantidade());
        assertEquals("Adequado", achado.situacao());
    }

    @Test
    void qrCodeComEnderecoEncontraPeloId() {
        when(componenteRepository.findById(7L)).thenReturn(Optional.of(resistor));

        assertTrue(service.buscar("http://192.168.0.10:8080/componentes/7").isPresent());
        assertTrue(service.buscar("https://estoque.empresa.com/componentes/7?origem=etiqueta").isPresent());
        verify(componenteRepository, never()).findByCodigoIgnoreCase(any());
    }

    @Test
    void textoVazioIdInexistenteEIdGigantesNaoDaoErro() {
        when(componenteRepository.findById(99L)).thenReturn(Optional.empty());

        assertTrue(service.buscar(null).isEmpty());
        assertTrue(service.buscar("   ").isEmpty());
        assertTrue(service.buscar("http://x/componentes/99").isEmpty());
        assertTrue(service.buscar("http://x/componentes/99999999999999999999").isEmpty());
    }

    // ---------- entrada e saída ----------

    @Test
    void entradaSomaERegistraComOrigemLeitorDeCodigo() {
        when(componenteRepository.buscarComBloqueio(List.of(7L))).thenReturn(List.of(resistor));

        Resultado r = service.movimentar(7L, "ENTRADA", 5);

        assertTrue(r.sucesso());
        assertEquals(15, r.quantidadeAtual());
        assertTrue(r.mensagem().contains("Estoque atual: 15"));
        assertEquals(15, resistor.getQuantidade());

        ArgumentCaptor<Movimentacao> captor = ArgumentCaptor.forClass(Movimentacao.class);
        verify(movimentacaoRepository).save(captor.capture());
        assertEquals(TipoMovimentacao.ENTRADA, captor.getValue().getTipo());
        assertEquals(OrigemMovimentacao.LEITOR_CODIGO, captor.getValue().getOrigem());
        assertEquals(10, captor.getValue().getSaldoAnterior());
        assertEquals(15, captor.getValue().getSaldoApos());
    }

    @Test
    void saidaSubtraiERegistra() {
        when(componenteRepository.buscarComBloqueio(List.of(7L))).thenReturn(List.of(resistor));

        Resultado r = service.movimentar(7L, "SAIDA", 4);

        assertEquals(6, r.quantidadeAtual());
        ArgumentCaptor<Movimentacao> captor = ArgumentCaptor.forClass(Movimentacao.class);
        verify(movimentacaoRepository).save(captor.capture());
        assertEquals(TipoMovimentacao.SAIDA, captor.getValue().getTipo());
        assertEquals(OrigemMovimentacao.LEITOR_CODIGO, captor.getValue().getOrigem());
    }

    @Test
    void saidaAcimaDoEstoqueERecusadaSemAlterarNada() {
        when(componenteRepository.buscarComBloqueio(List.of(7L))).thenReturn(List.of(resistor));

        assertThrows(IllegalArgumentException.class, () -> service.movimentar(7L, "SAIDA", 11));

        assertEquals(10, resistor.getQuantidade());
        verify(movimentacaoRepository, never()).save(any());
    }

    @Test
    void quantidadeInvalidaTipoInvalidoEComponenteInexistenteSaoRecusados() {
        assertThrows(IllegalArgumentException.class, () -> service.movimentar(7L, "ENTRADA", 0));
        assertThrows(IllegalArgumentException.class, () -> service.movimentar(7L, "ENTRADA", -3));
        assertThrows(IllegalArgumentException.class, () -> service.movimentar(7L, "ENTRADA", 1_000_001));
        assertThrows(IllegalArgumentException.class, () -> service.movimentar(7L, "AJUSTE", 1));
        assertThrows(IllegalArgumentException.class, () -> service.movimentar(null, "ENTRADA", 1));

        when(componenteRepository.buscarComBloqueio(List.of(8L))).thenReturn(List.of());
        IllegalArgumentException erro = assertThrows(IllegalArgumentException.class, () -> service.movimentar(8L, "ENTRADA", 1));
        assertEquals("Componente não encontrado.", erro.getMessage());
        verify(movimentacaoRepository, never()).save(any());
    }

    @Test
    void entradaQueEstouraOEstoqueERecusada() {
        resistor.setQuantidade(1_999_999_999);
        when(componenteRepository.buscarComBloqueio(List.of(7L))).thenReturn(List.of(resistor));

        assertThrows(IllegalArgumentException.class, () -> service.movimentar(7L, "ENTRADA", 1_000_000));

        assertEquals(1_999_999_999, resistor.getQuantidade());
        verify(movimentacaoRepository, never()).save(any());
    }
}