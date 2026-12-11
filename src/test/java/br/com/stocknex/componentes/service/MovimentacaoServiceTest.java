package br.com.stocknex.componentes.service;

import br.com.stocknex.componentes.model.Componente;
import br.com.stocknex.componentes.model.Movimentacao;
import br.com.stocknex.componentes.model.OrigemMovimentacao;
import br.com.stocknex.componentes.model.TipoMovimentacao;
import br.com.stocknex.componentes.repository.ComponenteRepository;
import br.com.stocknex.componentes.repository.MovimentacaoRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

// Testes simples do serviço, sem banco de dados (os repositórios são "de mentira")
@ExtendWith(MockitoExtension.class)
class MovimentacaoServiceTest {

    @Mock
    private MovimentacaoRepository movimentacaoRepository;
    @Mock
    private ComponenteRepository componenteRepository;

    private MovimentacaoService service;
    private Componente componente;

    @BeforeEach
    void preparar() {
        service = new MovimentacaoService(movimentacaoRepository, componenteRepository);
        componente = new Componente();
        componente.setNome("Resistor 10k");
        componente.setQuantidade(10);
    }

    // Pega a movimentação que foi enviada para o repositório
    private Movimentacao movimentacaoGravada() {
        ArgumentCaptor<Movimentacao> captor = ArgumentCaptor.forClass(Movimentacao.class);
        verify(movimentacaoRepository).save(captor.capture());
        return captor.getValue();
    }

    @Test
    void entradaSomaERegistraSaldos() {
        service.entrada(componente, 5, OrigemMovimentacao.MANUAL, "Compra");

        assertEquals(15, componente.getQuantidade());
        verify(componenteRepository).save(componente);
        Movimentacao m = movimentacaoGravada();
        assertEquals(TipoMovimentacao.ENTRADA, m.getTipo());
        assertEquals(OrigemMovimentacao.MANUAL, m.getOrigem());
        assertEquals(5, m.getQuantidade());
        assertEquals(10, m.getSaldoAnterior());
        assertEquals(15, m.getSaldoApos());
        assertEquals("Compra", m.getObservacao());
    }

    @Test
    void entradaComQuantidadeZeroEhRejeitada() {
        assertThrows(IllegalArgumentException.class,
                () -> service.entrada(componente, 0, OrigemMovimentacao.MANUAL, null));

        assertEquals(10, componente.getQuantidade());
        verifyNoInteractions(movimentacaoRepository, componenteRepository);
    }

    @Test
    void saidaSubtraiERegistraSaldos() {
        service.saida(componente, 4, OrigemMovimentacao.MANUAL, null);

        assertEquals(6, componente.getQuantidade());
        Movimentacao m = movimentacaoGravada();
        assertEquals(TipoMovimentacao.SAIDA, m.getTipo());
        assertEquals(4, m.getQuantidade());
        assertEquals(10, m.getSaldoAnterior());
        assertEquals(6, m.getSaldoApos());
    }

    @Test
    void saidaMaiorQueEstoqueEhRejeitadaSemAlterarNada() {
        IllegalArgumentException erro = assertThrows(IllegalArgumentException.class,
                () -> service.saida(componente, 11, OrigemMovimentacao.MANUAL, null));

        assertTrue(erro.getMessage().contains("Estoque insuficiente"));
        assertEquals(10, componente.getQuantidade());
        verifyNoInteractions(movimentacaoRepository, componenteRepository);
    }

    @Test
    void baixaBomRegistraTipoBaixaBom() {
        service.baixaBom(componente, 3, OrigemMovimentacao.BOM, "Montagem");

        assertEquals(7, componente.getQuantidade());
        Movimentacao m = movimentacaoGravada();
        assertEquals(TipoMovimentacao.BAIXA_BOM, m.getTipo());
        assertEquals(OrigemMovimentacao.BOM, m.getOrigem());
        assertEquals(10, m.getSaldoAnterior());
        assertEquals(7, m.getSaldoApos());
    }

    @Test
    void ajustarParaComDiferencaZeroNaoRegistra() {
        service.ajustarPara(componente, 10, TipoMovimentacao.AJUSTE_INVENTARIO, OrigemMovimentacao.INVENTARIO, null);

        assertEquals(10, componente.getQuantidade());
        verifyNoInteractions(movimentacaoRepository, componenteRepository);
    }

    @Test
    void ajustarParaRegistraDiferencaParaMenos() {
        service.ajustarPara(componente, 4, TipoMovimentacao.AJUSTE_INVENTARIO, OrigemMovimentacao.INVENTARIO, "Contagem");

        assertEquals(4, componente.getQuantidade());
        verify(componenteRepository).save(componente);
        Movimentacao m = movimentacaoGravada();
        assertEquals(TipoMovimentacao.AJUSTE_INVENTARIO, m.getTipo());
        assertEquals(6, m.getQuantidade());       // valor absoluto da diferença
        assertEquals(10, m.getSaldoAnterior());
        assertEquals(4, m.getSaldoApos());        // direção: 4 - 10 = -6
    }

    @Test
    void ajustarParaRegistraDiferencaParaMais() {
        service.ajustarPara(componente, 25, TipoMovimentacao.AJUSTE_MANUAL, OrigemMovimentacao.MANUAL, null);

        assertEquals(25, componente.getQuantidade());
        Movimentacao m = movimentacaoGravada();
        assertEquals(TipoMovimentacao.AJUSTE_MANUAL, m.getTipo());
        assertEquals(15, m.getQuantidade());
        assertEquals(10, m.getSaldoAnterior());
        assertEquals(25, m.getSaldoApos());
    }

    @Test
    void saldoInicialGravaCamposCorretosSemMexerNaQuantidade() {
        componente.setQuantidade(50);

        service.registrarSaldoInicial(componente, OrigemMovimentacao.MANUAL);

        assertEquals(50, componente.getQuantidade());
        verifyNoInteractions(componenteRepository);
        Movimentacao m = movimentacaoGravada();
        assertEquals(TipoMovimentacao.ENTRADA, m.getTipo());
        assertEquals(OrigemMovimentacao.MANUAL, m.getOrigem());
        assertEquals(50, m.getQuantidade());
        assertEquals(0, m.getSaldoAnterior());
        assertEquals(50, m.getSaldoApos());
        assertEquals("Saldo inicial", m.getObservacao());
    }

    @Test
    void ajusteJaAplicadoRegistraSemMexerNaQuantidade() {
        componente.setQuantidade(30); // a edição já gravou 30; antes eram 50

        service.registrarAjusteJaAplicado(componente, 50, OrigemMovimentacao.MANUAL);

        assertEquals(30, componente.getQuantidade());
        verifyNoInteractions(componenteRepository);
        Movimentacao m = movimentacaoGravada();
        assertEquals(TipoMovimentacao.AJUSTE_MANUAL, m.getTipo());
        assertEquals(20, m.getQuantidade());
        assertEquals(50, m.getSaldoAnterior());
        assertEquals(30, m.getSaldoApos());
    }

    @Test
    void ajusteJaAplicadoSemMudancaNaoRegistra() {
        service.registrarAjusteJaAplicado(componente, 10, OrigemMovimentacao.MANUAL);

        verifyNoInteractions(movimentacaoRepository, componenteRepository);
    }
}