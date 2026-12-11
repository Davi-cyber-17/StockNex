package br.com.stocknex.componentes.service;

import br.com.stocknex.componentes.relatorio.RelatorioService;
import br.com.stocknex.componentes.repository.ComponenteRepository;
import br.com.stocknex.componentes.repository.MovimentacaoRepository;
import br.com.stocknex.componentes.service.GraficoService.Ponto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

// Testa os dados dos gráficos (sem banco de dados). "Hoje" é 15/03/2026.
@ExtendWith(MockitoExtension.class)
class GraficoServiceTest {

    @Mock private ComponenteRepository componenteRepository;
    @Mock private MovimentacaoRepository movimentacaoRepository;

    private GraficoService service;

    @BeforeEach
    void preparar() {
        Clock relogio = Clock.fixed(Instant.parse("2026-03-15T12:00:00Z"), ZoneId.of("UTC"));
        service = new GraficoService(componenteRepository, movimentacaoRepository, relogio);
    }

    private Object[] linha(Object... valores) {
        return valores;
    }

    // ---------- consolidação do consumo por mês ----------

    @Test
    void consolidaOConsumoPreenchendoMesesSemMovimentoComZero() {
        List<Object[]> linhas = new ArrayList<>();
        linhas.add(linha(2026, 2, 30L));
        linhas.add(linha(2026, 4, 10L));

        List<Ponto> serie = GraficoService.consolidarConsumoMensal(linhas, YearMonth.of(2026, 1), YearMonth.of(2026, 4));

        assertEquals(4, serie.size());
        assertEquals("01/2026", serie.get(0).rotulo());
        assertEquals(0, serie.get(0).valor());
        assertEquals(30, serie.get(1).valor());
        assertEquals(0, serie.get(2).valor());
        assertEquals(10, serie.get(3).valor());
    }

    @Test
    void somaLinhasDoMesmoMesEIgnoraMesesForaDoIntervalo() {
        List<Object[]> linhas = new ArrayList<>();
        linhas.add(linha(2026, 2, 30L));
        linhas.add(linha(2026, 2, 5L));      // mesmo mês: soma
        linhas.add(linha(2025, 12, 99L));    // antes do início
        linhas.add(linha(2026, 5, 7L));      // depois do fim

        List<Ponto> serie = GraficoService.consolidarConsumoMensal(linhas, YearMonth.of(2026, 1), YearMonth.of(2026, 4));

        assertEquals(35, serie.get(1).valor());
        assertEquals(35, serie.stream().mapToLong(Ponto::valor).sum());   // o que ficou fora do intervalo não conta
    }

    @Test
    void serieAtravessaAVirada_DoAnoEmOrdemCronologica() {
        List<Ponto> serie = GraficoService.consolidarConsumoMensal(List.of(), YearMonth.of(2025, 11), YearMonth.of(2026, 2));

        assertEquals(List.of("11/2025", "12/2025", "01/2026", "02/2026"),
                serie.stream().map(Ponto::rotulo).toList());
    }

    @Test
    void consumoMensalUsaAJanelaDosUltimosMesesComOMesAtualEApenasSaidasEBaixasDeBom() {
        List<Object[]> linhas = new ArrayList<>();
        linhas.add(linha(2026, 3, 8L));
        when(movimentacaoRepository.somarPorMes(any(), any(), any())).thenReturn(linhas);

        List<Ponto> serie = service.consumoMensal(3);

        ArgumentCaptor<LocalDateTime> de = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<LocalDateTime> ate = ArgumentCaptor.forClass(LocalDateTime.class);
        verify(movimentacaoRepository).somarPorMes(de.capture(), ate.capture(), eq(RelatorioService.TIPOS_DE_CONSUMO));
        assertEquals(LocalDateTime.of(2026, 1, 1, 0, 0), de.getValue());
        assertEquals(LocalDateTime.of(2026, 4, 1, 0, 0), ate.getValue());
        assertEquals(3, serie.size());
        assertEquals(8, serie.get(2).valor());
    }

    @Test
    void quantidadeDeMesesFicaEntre1E36() {
        when(movimentacaoRepository.somarPorMes(any(), any(), any())).thenReturn(List.of());

        assertEquals(1, service.consumoMensal(0).size());
        assertEquals(36, service.consumoMensal(100).size());
    }

    // ---------- outros gráficos ----------

    @Test
    void componentesSemCategoriaViramSemCategoria() {
        List<Object[]> linhas = new ArrayList<>();
        linhas.add(linha("Resistor", 500L, 12L));
        linhas.add(linha(null, 40L, 3L));
        when(componenteRepository.somarPorCategoria()).thenReturn(linhas);

        List<Ponto> pontos = service.estoquePorCategoria();

        assertEquals("Resistor", pontos.get(0).rotulo());
        assertEquals(500, pontos.get(0).valor());
        assertEquals(12, pontos.get(0).itens());
        assertEquals("Sem categoria", pontos.get(1).rotulo());
    }

    @Test
    void maisMovimentadosAceitaSo30_90E365Dias() {
        List<Object[]> linhas = new ArrayList<>();
        linhas.add(linha("R-1", "Resistor", 42L));
        when(movimentacaoRepository.maisMovimentados(any(), any(Pageable.class))).thenReturn(linhas);

        List<Ponto> pontos = service.maisMovimentados(7);   // 7 não é permitido: vale 90

        ArgumentCaptor<LocalDateTime> desde = ArgumentCaptor.forClass(LocalDateTime.class);
        ArgumentCaptor<Pageable> pagina = ArgumentCaptor.forClass(Pageable.class);
        verify(movimentacaoRepository).maisMovimentados(desde.capture(), pagina.capture());
        assertEquals(LocalDateTime.of(2025, 12, 15, 0, 0), desde.getValue());
        assertEquals(GraficoService.TOP_MAIS_MOVIMENTADOS, pagina.getValue().getPageSize());
        assertEquals("R-1 — Resistor", pontos.get(0).rotulo());
        assertEquals(42, pontos.get(0).valor());
    }
}
