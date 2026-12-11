package br.com.stocknex.componentes.relatorio;

import br.com.stocknex.componentes.model.Componente;
import br.com.stocknex.componentes.model.OrigemMovimentacao;
import br.com.stocknex.componentes.model.TipoMovimentacao;
import br.com.stocknex.componentes.repository.ComponenteFornecedorRepository;
import br.com.stocknex.componentes.repository.ComponenteRepository;
import br.com.stocknex.componentes.repository.MovimentacaoRepository;
import br.com.stocknex.componentes.service.ValorEstoqueService;
import br.com.stocknex.componentes.service.ValorEstoqueService.ItemValor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// Monta os dados de cada relatório no formato único (RelatorioDados).
// Relatórios que podem ser grandes (inventário e movimentações) são lidos em páginas;
// os agregados (críticos, consumo, valor, compras) já são pequenos por natureza.
@Service
public class RelatorioService {
    public static final int TAMANHO_PAGINA = 1000;
    public static final int LINHAS_PREVIA = 200;
    private static final double DIAS_POR_MES = 30.4375;

    // Período de datas (as duas pontas incluídas)
    public record Periodo(LocalDate de, LocalDate ate) {
        public LocalDateTime inicio() { return de.atStartOfDay(); }

        // Fim exclusivo: o dia final inteiro entra no período
        public LocalDateTime fimExclusivo() { return ate.plusDays(1).atStartOfDay(); }

        public long dias() { return ChronoUnit.DAYS.between(de, ate) + 1; }

        public String descricao() { return "Período: " + Formatos.data(de) + " a " + Formatos.data(ate); }
    }

    private final ComponenteRepository componenteRepository;
    private final MovimentacaoRepository movimentacaoRepository;
    private final ComponenteFornecedorRepository vinculoRepository;
    private final ValorEstoqueService valorEstoqueService;
    private final Clock relogio;

    public RelatorioService(ComponenteRepository componenteRepository, MovimentacaoRepository movimentacaoRepository,
                            ComponenteFornecedorRepository vinculoRepository, ValorEstoqueService valorEstoqueService,
                            Clock relogio) {
        this.componenteRepository = componenteRepository;
        this.movimentacaoRepository = movimentacaoRepository;
        this.vinculoRepository = vinculoRepository;
        this.valorEstoqueService = valorEstoqueService;
        this.relogio = relogio;
    }

    public LocalDate hoje() {
        return LocalDate.now(relogio);
    }

    // Sem datas, vale "os últimos 30 dias até hoje"
    public static Periodo resolverPeriodo(LocalDate de, LocalDate ate, LocalDate hoje) {
        LocalDate fim = ate != null ? ate : hoje;
        LocalDate inicio = de != null ? de : fim.minusDays(29);
        if (inicio.isAfter(fim)) {
            throw new IllegalArgumentException("A data inicial não pode ser depois da data final.");
        }
        return new Periodo(inicio, fim);
    }

    // As datas e o tipo só importam nos relatórios que usam período (ver RelatorioTipo)
    @Transactional(readOnly = true)
    public RelatorioDados gerar(RelatorioTipo tipo, LocalDate de, LocalDate ate, String tipoMovimentacao) {
        return switch (tipo) {
            case INVENTARIO -> inventario();
            case CRITICOS -> criticos();
            case MOVIMENTACOES -> movimentacoes(resolverPeriodo(de, ate, hoje()), lerTipo(tipoMovimentacao));
            case CONSUMO -> consumo(resolverPeriodo(de, ate, hoje()));
            case VALOR -> valor();
            case COMPRAS -> compras();
        };
    }

    // ---------- 1. inventário atual ----------

    private RelatorioDados inventario() {
        long total = componenteRepository.count();
        Iterable<List<Object>> linhas = new LinhasPaginadas(TAMANHO_PAGINA, pagina ->
                componenteRepository.listarInventario(PageRequest.of(pagina, TAMANHO_PAGINA)).stream()
                        .map(this::linhaInventario).toList());
        return new RelatorioDados(RelatorioTipo.INVENTARIO.getTitulo(), "",
                List.of(Coluna.texto("Código"), Coluna.texto("Componente"), Coluna.texto("Categoria"),
                        Coluna.texto("Localização"), Coluna.numero("Quantidade"), Coluna.numero("Mínimo"),
                        Coluna.numero("Máximo"), Coluna.texto("Situação")),
                total, linhas, List.of("Total de componentes: " + Formatos.texto(total)));
    }

    private List<Object> linhaInventario(Object[] l) {
        Integer quantidade = (Integer) l[4];
        Integer minimo = (Integer) l[5];
        Integer maximo = (Integer) l[6];
        return Arrays.<Object>asList(l[0], l[1], l[2] == null ? "Sem categoria" : l[2], l[3],
                quantidade, minimo, maximo, situacao(quantidade, minimo, maximo));
    }

    // Mesma regra de Componente.getStatusEstoque()
    static String situacao(Integer quantidade, Integer minimo, Integer maximo) {
        if (quantidade == null || minimo == null || maximo == null) return "Não definido";
        if (quantidade < minimo) return "Abaixo do mínimo";
        if (quantidade > maximo) return "Acima do máximo";
        return "Adequado";
    }

    // ---------- 2. itens críticos ----------

    private RelatorioDados criticos() {
        List<Componente> abaixo = componenteRepository.listarAbaixoDoMinimo();
        List<List<Object>> linhas = new ArrayList<>();
        for (Componente c : abaixo) {
            int faltam = c.getEstoqueMinimo() - c.getQuantidade();
            linhas.add(Arrays.<Object>asList(c.getCodigo(), c.getNome(), nomeCategoria(c), c.getLocalizacao(),
                    c.getQuantidade(), c.getEstoqueMinimo(), faltam));
        }
        return new RelatorioDados(RelatorioTipo.CRITICOS.getTitulo(), "",
                List.of(Coluna.texto("Código"), Coluna.texto("Componente"), Coluna.texto("Categoria"),
                        Coluna.texto("Localização"), Coluna.numero("Quantidade"), Coluna.numero("Mínimo"),
                        Coluna.numero("Faltam para o mínimo")),
                linhas.size(), linhas, List.of("Itens abaixo do mínimo: " + linhas.size()));
    }

    // ---------- 3. movimentações por período ----------

    private RelatorioDados movimentacoes(Periodo periodo, TipoMovimentacao filtro) {
        List<TipoMovimentacao> tipos = filtro == null ? List.of(TipoMovimentacao.values()) : List.of(filtro);
        long total = movimentacaoRepository.contarPorPeriodo(periodo.inicio(), periodo.fimExclusivo(), tipos);
        Iterable<List<Object>> linhas = new LinhasPaginadas(TAMANHO_PAGINA, pagina ->
                movimentacaoRepository.listarPorPeriodo(periodo.inicio(), periodo.fimExclusivo(), tipos,
                        PageRequest.of(pagina, TAMANHO_PAGINA)).stream().map(this::linhaMovimentacao).toList());

        String subtitulo = periodo.descricao() + (filtro == null ? "" : " • Tipo: " + rotuloTipo(filtro));
        return new RelatorioDados(RelatorioTipo.MOVIMENTACOES.getTitulo(), subtitulo,
                List.of(Coluna.texto("Data e hora"), Coluna.texto("Código"), Coluna.texto("Componente"),
                        Coluna.texto("Tipo"), Coluna.texto("Origem"), Coluna.numero("Quantidade"),
                        Coluna.numero("Saldo anterior"), Coluna.numero("Saldo após"), Coluna.texto("Observação")),
                total, linhas, List.of("Movimentações no período: " + Formatos.texto(total)));
    }

    private List<Object> linhaMovimentacao(Object[] l) {
        return Arrays.<Object>asList(l[0], l[1], l[2], rotuloTipo((TipoMovimentacao) l[3]),
                rotuloOrigem((OrigemMovimentacao) l[4]), l[5], l[6], l[7], l[8]);
    }

    private TipoMovimentacao lerTipo(String texto) {
        if (texto == null || texto.isBlank()) return null;
        try {
            return TipoMovimentacao.valueOf(texto.trim());
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Tipo de movimentação inválido.");
        }
    }

    public static String rotuloTipo(TipoMovimentacao tipo) {
        return switch (tipo) {
            case ENTRADA -> "Entrada";
            case SAIDA -> "Saída";
            case AJUSTE_MANUAL -> "Ajuste manual";
            case AJUSTE_INVENTARIO -> "Ajuste de inventário";
            case BAIXA_BOM -> "Baixa de BOM";
        };
    }

    public static String rotuloOrigem(OrigemMovimentacao origem) {
        return switch (origem) {
            case MANUAL -> "Manual";
            case INVENTARIO -> "Inventário";
            case BOM -> "BOM";
            case LEITOR_CODIGO -> "Leitor de código";
        };
    }

    // ---------- 4. consumo por componente ----------

    // Consumo = saídas + baixas de BOM (entradas e ajustes não contam)
    public static final List<TipoMovimentacao> TIPOS_DE_CONSUMO =
            List.of(TipoMovimentacao.SAIDA, TipoMovimentacao.BAIXA_BOM);

    private RelatorioDados consumo(Periodo periodo) {
        List<Object[]> agregado = movimentacaoRepository.somarPorComponente(
                periodo.inicio(), periodo.fimExclusivo(), TIPOS_DE_CONSUMO);

        List<List<Object>> linhas = new ArrayList<>();
        long consumoTotal = 0;
        for (Object[] l : agregado) {
            long soma = ((Number) l[2]).longValue();
            long movimentos = ((Number) l[3]).longValue();
            consumoTotal += soma;
            linhas.add(Arrays.<Object>asList(l[0], l[1], soma, movimentos, mediaMensal(soma, periodo.dias())));
        }
        return new RelatorioDados(RelatorioTipo.CONSUMO.getTitulo(), periodo.descricao(),
                List.of(Coluna.texto("Código"), Coluna.texto("Componente"), Coluna.numero("Total consumido"),
                        Coluna.numero("Nº de saídas"), Coluna.numero("Média por mês")),
                linhas.size(), linhas,
                List.of("Total consumido no período: " + Formatos.texto(consumoTotal) + " unidade(s)",
                        "Componentes com consumo: " + linhas.size(),
                        "Média por mês = total consumido ÷ meses do período (no mínimo 1 mês)."));
    }

    // Média por mês = total ÷ meses do período; períodos menores que 1 mês contam como 1 mês
    public static double mediaMensal(long total, long dias) {
        double meses = Math.max(1.0, dias / DIAS_POR_MES);
        return total / meses;
    }

    // ---------- 5. valor em estoque ----------

    private RelatorioDados valor() {
        ValorEstoqueService.Resumo resumo = valorEstoqueService.calcular();
        List<List<Object>> linhas = new ArrayList<>();
        for (ItemValor item : resumo.itens()) {
            Componente c = item.componente();
            linhas.add(Arrays.<Object>asList(c.getCodigo(), c.getNome(), c.getQuantidade(),
                    item.temPreco() ? item.precoUnitario() : "sem preço",
                    item.temPreco() ? item.origem() : "—",
                    item.temPreco() ? item.valor() : "sem preço"));
        }
        List<String> resumoTexto = new ArrayList<>();
        resumoTexto.add("Valor total em estoque: " + Formatos.moeda(resumo.valorTotal()));
        resumoTexto.add("Itens com preço: " + resumo.itensComPreco());
        resumoTexto.add("Itens sem preço: " + resumo.itensSemPreco() + " (não entram no total)");
        return new RelatorioDados(RelatorioTipo.VALOR.getTitulo(), "",
                List.of(Coluna.texto("Código"), Coluna.texto("Componente"), Coluna.numero("Quantidade"),
                        Coluna.numero("Preço unitário"), Coluna.texto("Origem do preço"), Coluna.numero("Valor do item")),
                linhas.size(), linhas, resumoTexto);
    }

    // ---------- 6. lista de compras ----------

    private RelatorioDados compras() {
        ListaCompras.Resultado compras = ListaCompras.montar(
                componenteRepository.listarAbaixoDoMinimo(), vinculoRepository.listarPreferenciais());

        List<List<Object>> linhas = new ArrayList<>();
        for (ListaCompras.Item item : compras.itens()) {
            Componente c = item.componente();
            linhas.add(Arrays.<Object>asList(c.getCodigo(), c.getNome(), c.getQuantidade(), c.getEstoqueMinimo(),
                    c.getEstoqueMaximo(), item.sugestao(),
                    item.fornecedor() == null ? "sem fornecedor preferencial" : item.fornecedor().getFornecedor().getNome(),
                    item.preco() == null ? "sem preço" : item.preco(),
                    item.fornecedor() == null ? null : item.fornecedor().getPrazoEntregaDias(),
                    item.custo() == null ? "sem preço" : item.custo()));
        }
        List<String> resumo = new ArrayList<>();
        resumo.add("Itens a comprar: " + linhas.size());
        resumo.add("Custo estimado total: " + Formatos.moeda(compras.custoTotal())
                + (compras.semPreco() > 0 ? " (" + compras.semPreco() + " item(ns) sem preço não entram)" : ""));
        resumo.add("Sugestão de compra = estoque máximo - quantidade atual.");
        return new RelatorioDados(RelatorioTipo.COMPRAS.getTitulo(), "",
                List.of(Coluna.texto("Código"), Coluna.texto("Componente"), Coluna.numero("Atual"),
                        Coluna.numero("Mínimo"), Coluna.numero("Máximo"), Coluna.numero("Sugestão de compra"),
                        Coluna.texto("Fornecedor preferencial"), Coluna.numero("Preço unitário"),
                        Coluna.numero("Prazo (dias)"), Coluna.numero("Custo estimado")),
                linhas.size(), linhas, resumo);
    }

    private String nomeCategoria(Componente c) {
        return c.getCategoria() == null ? "Sem categoria" : c.getCategoria().getNome();
    }
}
