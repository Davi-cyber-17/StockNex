package br.com.stocknex.componentes.service;

import br.com.stocknex.componentes.relatorio.RelatorioService;
import br.com.stocknex.componentes.repository.ComponenteRepository;
import br.com.stocknex.componentes.repository.MovimentacaoRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Dados dos três gráficos. Todas as contas são feitas pelo banco (consultas agrupadas):
// nenhuma consulta por componente, então não há N+1.
@Service
public class GraficoService {
    public static final int TOP_MAIS_MOVIMENTADOS = 10;

    // Um ponto do gráfico: texto do eixo, valor principal e número de itens (usado no gráfico de categorias)
    public record Ponto(String rotulo, long valor, long itens) {}

    private final ComponenteRepository componenteRepository;
    private final MovimentacaoRepository movimentacaoRepository;
    private final Clock relogio;

    public GraficoService(ComponenteRepository componenteRepository, MovimentacaoRepository movimentacaoRepository,
                          Clock relogio) {
        this.componenteRepository = componenteRepository;
        this.movimentacaoRepository = movimentacaoRepository;
        this.relogio = relogio;
    }

    // Soma das quantidades por categoria ("Sem categoria" para os componentes sem categoria)
    @Transactional(readOnly = true)
    public List<Ponto> estoquePorCategoria() {
        List<Ponto> pontos = new ArrayList<>();
        for (Object[] linha : componenteRepository.somarPorCategoria()) {
            String nome = linha[0] == null ? "Sem categoria" : (String) linha[0];
            pontos.add(new Ponto(nome, ((Number) linha[1]).longValue(), ((Number) linha[2]).longValue()));
        }
        return pontos;
    }

    // Os 10 componentes com mais movimentações nos últimos 30, 90 ou 365 dias
    @Transactional(readOnly = true)
    public List<Ponto> maisMovimentados(int dias) {
        LocalDate desde = LocalDate.now(relogio).minusDays(normalizarDias(dias));
        List<Ponto> pontos = new ArrayList<>();
        for (Object[] linha : movimentacaoRepository.maisMovimentados(
                desde.atStartOfDay(), PageRequest.of(0, TOP_MAIS_MOVIMENTADOS))) {
            long movimentacoes = ((Number) linha[2]).longValue();
            pontos.add(new Ponto(linha[0] + " — " + linha[1], movimentacoes, movimentacoes));
        }
        return pontos;
    }

    // Consumo (saídas + baixas de BOM) dos últimos N meses, incluindo o mês atual
    @Transactional(readOnly = true)
    public List<Ponto> consumoMensal(int meses) {
        int quantidade = Math.max(1, Math.min(36, meses));
        YearMonth fim = YearMonth.from(LocalDate.now(relogio));
        YearMonth inicio = fim.minusMonths(quantidade - 1L);
        List<Object[]> linhas = movimentacaoRepository.somarPorMes(
                inicio.atDay(1).atStartOfDay(), fim.plusMonths(1).atDay(1).atStartOfDay(),
                RelatorioService.TIPOS_DE_CONSUMO);
        return consolidarConsumoMensal(linhas, inicio, fim);
    }

    // Transforma as linhas [ano, mês, soma] em uma série contínua de inicio até fim:
    // meses sem consumo aparecem com zero, em ordem cronológica, e linhas fora do intervalo são ignoradas.
    public static List<Ponto> consolidarConsumoMensal(List<Object[]> linhas, YearMonth inicio, YearMonth fim) {
        Map<YearMonth, Long> somaPorMes = new HashMap<>();
        for (Object[] linha : linhas) {
            YearMonth mes = YearMonth.of(((Number) linha[0]).intValue(), ((Number) linha[1]).intValue());
            if (mes.isBefore(inicio) || mes.isAfter(fim)) continue;
            somaPorMes.merge(mes, ((Number) linha[2]).longValue(), Long::sum);
        }

        List<Ponto> serie = new ArrayList<>();
        for (YearMonth mes = inicio; !mes.isAfter(fim); mes = mes.plusMonths(1)) {
            serie.add(new Ponto(rotuloDoMes(mes), somaPorMes.getOrDefault(mes, 0L), 0));
        }
        return serie;
    }

    // 03/2026
    static String rotuloDoMes(YearMonth mes) {
        return String.format("%02d/%d", mes.getMonthValue(), mes.getYear());
    }

    // Só 30, 90 e 365 dias; qualquer outro valor vira 90
    static int normalizarDias(int dias) {
        return (dias == 30 || dias == 90 || dias == 365) ? dias : 90;
    }
}
