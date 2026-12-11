package br.com.stocknex.componentes.relatorio;

import br.com.stocknex.componentes.model.Componente;
import br.com.stocknex.componentes.model.OrigemMovimentacao;
import br.com.stocknex.componentes.model.TipoMovimentacao;
import br.com.stocknex.componentes.relatorio.RelatorioService.Periodo;
import br.com.stocknex.componentes.repository.ComponenteFornecedorRepository;
import br.com.stocknex.componentes.repository.ComponenteRepository;
import br.com.stocknex.componentes.repository.MovimentacaoRepository;
import br.com.stocknex.componentes.service.ValorEstoqueService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

// Testa a montagem dos relatórios (sem banco de dados). "Hoje" é 15/03/2026.
@ExtendWith(MockitoExtension.class)
class RelatorioServiceTest {

    @Mock private ComponenteRepository componenteRepository;
    @Mock private MovimentacaoRepository movimentacaoRepository;
    @Mock private ComponenteFornecedorRepository vinculoRepository;
    @Mock private ValorEstoqueService valorEstoqueService;

    private RelatorioService service;

    @BeforeEach
    void preparar() {
        Clock relogio = Clock.fixed(Instant.parse("2026-03-15T12:00:00Z"), ZoneId.of("UTC"));
        service = new RelatorioService(componenteRepository, movimentacaoRepository, vinculoRepository,
                valorEstoqueService, relogio);
    }

    // ---------- período ----------

    @Test
    void semDatasVale_osUltimos30DiasAteHoje() {
        Periodo periodo = RelatorioService.resolverPeriodo(null, null, LocalDate.of(2026, 3, 15));

        assertEquals(LocalDate.of(2026, 2, 14), periodo.de());
        assertEquals(LocalDate.of(2026, 3, 15), periodo.ate());
        assertEquals(30, periodo.dias());
    }

    @Test
    void oDiaFinalEntraInteiroNoPeriodo() {
        Periodo periodo = RelatorioService.resolverPeriodo(LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31), LocalDate.now());

        assertEquals(LocalDateTime.of(2026, 3, 1, 0, 0), periodo.inicio());
        assertEquals(LocalDateTime.of(2026, 4, 1, 0, 0), periodo.fimExclusivo());
    }

    @Test
    void dataInicialDepoisDaFinalERecusada() {
        IllegalArgumentException erro = assertThrows(IllegalArgumentException.class,
                () -> RelatorioService.resolverPeriodo(LocalDate.of(2026, 3, 10), LocalDate.of(2026, 3, 1), LocalDate.now()));

        assertEquals("A data inicial não pode ser depois da data final.", erro.getMessage());
    }

    // ---------- média mensal ----------

    @Test
    void periodoMenorQueUmMesContaComoUmMes() {
        assertEquals(30.0, RelatorioService.mediaMensal(30, 10), 0.0001);
        assertEquals(30.0, RelatorioService.mediaMensal(30, 30), 0.0001);
    }

    @Test
    void periodoDeUmAnoDivideOTotalPelosMeses() {
        assertEquals(5.0, RelatorioService.mediaMensal(60, 365), 0.01);   // 365 dias = 11,99 meses
    }

    // ---------- relatórios ----------

    @Test
    void consumoPorComponenteTrazTotalNumeroDeSaidasEMediaMensal() {
        List<Object[]> agregado = new ArrayList<>();
        agregado.add(new Object[]{"R-1", "Resistor", 60L, 6L});
        agregado.add(new Object[]{"C-1", "Capacitor", 10L, 2L});
        when(movimentacaoRepository.somarPorComponente(any(), any(), any())).thenReturn(agregado);

        RelatorioDados dados = service.gerar(RelatorioTipo.CONSUMO, LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 30), null);

        ArgumentCaptor<LocalDateTime> ate = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(movimentacaoRepository).somarPorComponente(any(), ate.capture(), eq(RelatorioService.TIPOS_DE_CONSUMO));
        assertEquals(LocalDateTime.of(2026, 1, 31, 0, 0), ate.getValue());   // o dia 30 entra inteiro
        assertEquals(2, dados.totalLinhas());
        List<Object> primeira = dados.primeiras(1).get(0);
        assertEquals("R-1", primeira.get(0));
        assertEquals(60L, primeira.get(2));
        assertEquals(6L, primeira.get(3));
        assertEquals(60.0, (Double) primeira.get(4), 0.0001);   // 30 dias = menos de 1 mês: média = total
        assertTrue(dados.resumo().get(0).contains("70"));
    }

    @Test
    void inventarioLeAsLinhasSoQuandoAlguemPede() {
        when(componenteRepository.count()).thenReturn(1L);
        List<Object[]> pagina = new ArrayList<>();
        pagina.add(new Object[]{"A-1", "Resistor", null, "Gaveta 1", 5, 10, 20});
        when(componenteRepository.listarInventario(any(Pageable.class))).thenReturn(pagina);

        RelatorioDados dados = service.gerar(RelatorioTipo.INVENTARIO, null, null, null);

        verify(componenteRepository, never()).listarInventario(any());   // nada foi lido ainda
        List<Object> linha = dados.primeiras(10).get(0);
        assertEquals("Sem categoria", linha.get(2));
        assertEquals("Abaixo do mínimo", linha.get(7));
        verify(componenteRepository, times(1)).listarInventario(any(Pageable.class));
    }

    @Test
    void situacaoSegueARegraDoStatusDoEstoque() {
        assertEquals("Abaixo do mínimo", RelatorioService.situacao(4, 5, 10));
        assertEquals("Adequado", RelatorioService.situacao(5, 5, 10));
        assertEquals("Adequado", RelatorioService.situacao(10, 5, 10));
        assertEquals("Acima do máximo", RelatorioService.situacao(11, 5, 10));
    }

    @Test
    void movimentacoesUsamOPeriodoETraduzemTipoEOrigem() {
        when(movimentacaoRepository.contarPorPeriodo(any(), any(), any())).thenReturn(1L);
        List<Object[]> pagina = new ArrayList<>();
        pagina.add(new Object[]{LocalDateTime.of(2026, 3, 10, 9, 30), "R-1", "Resistor",
                TipoMovimentacao.BAIXA_BOM, OrigemMovimentacao.BOM, 20, 100, 80, null});
        when(movimentacaoRepository.listarPorPeriodo(any(), any(), any(), any(Pageable.class))).thenReturn(pagina);

        RelatorioDados dados = service.gerar(RelatorioTipo.MOVIMENTACOES,
                LocalDate.of(2026, 3, 1), LocalDate.of(2026, 3, 31), "BAIXA_BOM");

        List<Object> linha = dados.primeiras(1).get(0);
        assertEquals("Baixa de BOM", linha.get(3));
        assertEquals("BOM", linha.get(4));
        assertNull(linha.get(8));
        assertTrue(dados.subtitulo().contains("01/03/2026") && dados.subtitulo().contains("Baixa de BOM"));
        verify(movimentacaoRepository).contarPorPeriodo(any(), any(), eq(List.of(TipoMovimentacao.BAIXA_BOM)));
    }

    @Test
    void tipoDeMovimentacaoInvalidoViraMensagemClara() {
        IllegalArgumentException erro = assertThrows(IllegalArgumentException.class,
                () -> service.gerar(RelatorioTipo.MOVIMENTACOES, null, null, "VOANDO"));

        assertEquals("Tipo de movimentação inválido.", erro.getMessage());
    }

    @Test
    void listaDeComprasMostraSugestaoEResumo() {
        Componente c = new Componente();
        c.setId(1L);
        c.setCodigo("R-1");
        c.setNome("Resistor");
        c.setQuantidade(2);
        c.setEstoqueMinimo(10);
        c.setEstoqueMaximo(30);
        when(componenteRepository.listarAbaixoDoMinimo()).thenReturn(List.of(c));
        when(vinculoRepository.listarPreferenciais()).thenReturn(List.of());

        RelatorioDados dados = service.gerar(RelatorioTipo.COMPRAS, null, null, null);

        List<Object> linha = dados.primeiras(1).get(0);
        assertEquals(28, linha.get(5));                                  // 30 - 2
        assertEquals("sem fornecedor preferencial", linha.get(6));
        assertEquals("sem preço", linha.get(9));
        assertTrue(dados.resumo().get(0).contains("Itens a comprar: 1"));
    }
}
