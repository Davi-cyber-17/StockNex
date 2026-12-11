package br.com.stocknex.componentes.controller;

import br.com.stocknex.componentes.model.TipoMovimentacao;
import br.com.stocknex.componentes.relatorio.ExportadorExcel;
import br.com.stocknex.componentes.relatorio.ExportadorPdf;
import br.com.stocknex.componentes.relatorio.Formatos;
import br.com.stocknex.componentes.relatorio.RelatorioDados;
import br.com.stocknex.componentes.relatorio.RelatorioService;
import br.com.stocknex.componentes.relatorio.RelatorioService.Periodo;
import br.com.stocknex.componentes.relatorio.RelatorioTipo;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

// Módulo único de relatórios: a mesma tela e os mesmos exportadores atendem a todos os tipos.
//   /relatorios                  índice
//   /relatorios/{tipo}           prévia na tela (com filtros, quando o relatório usa período)
//   /relatorios/{tipo}/pdf       exporta PDF
//   /relatorios/{tipo}/excel     exporta Excel
@Controller
@RequestMapping("/relatorios")
public class RelatorioController {
    private final RelatorioService service;
    private final ExportadorPdf exportadorPdf;
    private final ExportadorExcel exportadorExcel;
    private final Clock relogio;

    public RelatorioController(RelatorioService service, ExportadorPdf exportadorPdf,
                               ExportadorExcel exportadorExcel, Clock relogio) {
        this.service = service;
        this.exportadorPdf = exportadorPdf;
        this.exportadorExcel = exportadorExcel;
        this.relogio = relogio;
    }

    @GetMapping
    public String indice(Model model) {
        model.addAttribute("tipos", RelatorioTipo.values());
        return "relatorios/indice";
    }

    @GetMapping("/{slug}")
    public String ver(@PathVariable String slug,
                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
                      @RequestParam(required = false) String tipoMov,
                      Model model, RedirectAttributes redirect) {
        Optional<RelatorioTipo> encontrado = RelatorioTipo.porSlug(slug);
        if (encontrado.isEmpty()) {
            redirect.addFlashAttribute("erro", "Relatório não encontrado.");
            return "redirect:/relatorios";
        }
        RelatorioTipo tipo = encontrado.get();

        try {
            // Os filtros aparecem já preenchidos (últimos 30 dias, se ninguém informou datas)
            Periodo periodo = RelatorioService.resolverPeriodo(de, ate, service.hoje());
            RelatorioDados dados = service.gerar(tipo, periodo.de(), periodo.ate(), tipoMov);

            // Prévia: só as primeiras linhas, já formatadas como texto
            List<List<String>> previa = new ArrayList<>();
            for (List<Object> linha : dados.primeiras(RelatorioService.LINHAS_PREVIA)) {
                List<String> textos = new ArrayList<>();
                for (Object celula : linha) textos.add(Formatos.texto(celula));
                previa.add(textos);
            }

            model.addAttribute("tipo", tipo);
            model.addAttribute("dados", dados);
            model.addAttribute("previa", previa);
            model.addAttribute("cortou", dados.totalLinhas() > RelatorioService.LINHAS_PREVIA);
            model.addAttribute("limitePrevia", RelatorioService.LINHAS_PREVIA);
            model.addAttribute("de", periodo.de());
            model.addAttribute("ate", periodo.ate());
            model.addAttribute("tipoMov", tipoMov == null ? "" : tipoMov);
            model.addAttribute("tiposMov", TipoMovimentacao.values());
            model.addAttribute("consulta", montarConsulta(tipo, periodo, tipoMov));
            return "relatorios/relatorio";
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
            return "redirect:/relatorios/" + slug;
        }
    }

    // O handler escreve direto na resposta; devolve null quando deu certo e um redirect quando deu erro
    @GetMapping("/{slug}/pdf")
    public String pdf(@PathVariable String slug,
                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
                      @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
                      @RequestParam(required = false) String tipoMov,
                      HttpServletResponse resposta, RedirectAttributes redirect) throws IOException {
        Optional<RelatorioTipo> tipo = RelatorioTipo.porSlug(slug);
        if (tipo.isEmpty()) return erro(redirect, "Relatório não encontrado.", "/relatorios");
        try {
            RelatorioDados dados = dadosParaExportar(tipo.get(), de, ate, tipoMov);
            prepararDownload(resposta, ExportadorPdf.TIPO_ARQUIVO, nomeDoArquivo(tipo.get(), "pdf"));
            exportadorPdf.exportar(dados, textoDeGeracao(), resposta.getOutputStream());
            return null;
        } catch (IllegalArgumentException e) {
            return erro(redirect, e.getMessage(), "/relatorios/" + slug);
        }
    }

    @GetMapping("/{slug}/excel")
    public String excel(@PathVariable String slug,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
                        @RequestParam(required = false) String tipoMov,
                        HttpServletResponse resposta, RedirectAttributes redirect) throws IOException {
        Optional<RelatorioTipo> tipo = RelatorioTipo.porSlug(slug);
        if (tipo.isEmpty()) return erro(redirect, "Relatório não encontrado.", "/relatorios");
        try {
            RelatorioDados dados = dadosParaExportar(tipo.get(), de, ate, tipoMov);
            prepararDownload(resposta, ExportadorExcel.TIPO_ARQUIVO, nomeDoArquivo(tipo.get(), "xlsx"));
            exportadorExcel.exportar(dados, textoDeGeracao(), resposta.getOutputStream());
            return null;
        } catch (IllegalArgumentException e) {
            return erro(redirect, e.getMessage(), "/relatorios/" + slug);
        }
    }

    // As validações (datas, tipo) acontecem aqui, ANTES de começar a escrever a resposta
    private RelatorioDados dadosParaExportar(RelatorioTipo tipo, LocalDate de, LocalDate ate, String tipoMov) {
        Periodo periodo = RelatorioService.resolverPeriodo(de, ate, service.hoje());
        return service.gerar(tipo, periodo.de(), periodo.ate(), tipoMov);
    }

    private void prepararDownload(HttpServletResponse resposta, String tipoArquivo, String nome) {
        resposta.setContentType(tipoArquivo);
        resposta.setHeader("Content-Disposition", "attachment; filename=\"" + nome + "\"");
    }

    private String nomeDoArquivo(RelatorioTipo tipo, String extensao) {
        return "relatorio-" + tipo.getSlug() + "-" + LocalDate.now(relogio).format(DateTimeFormatter.BASIC_ISO_DATE)
                + "." + extensao;
    }

    private String textoDeGeracao() {
        return "Gerado em " + Formatos.dataHora(LocalDateTime.now(relogio));
    }

    // Parâmetros repetidos nos botões PDF e Excel (só os que o relatório usa)
    private String montarConsulta(RelatorioTipo tipo, Periodo periodo, String tipoMov) {
        if (!tipo.isUsaPeriodo()) return "";
        String consulta = "de=" + periodo.de() + "&ate=" + periodo.ate();
        if (tipo.isUsaTipo() && tipoMov != null && !tipoMov.isBlank()) consulta += "&tipoMov=" + tipoMov;
        return consulta;
    }

    private String erro(RedirectAttributes redirect, String mensagem, String destino) {
        redirect.addFlashAttribute("erro", mensagem);
        return "redirect:" + destino;
    }
}
