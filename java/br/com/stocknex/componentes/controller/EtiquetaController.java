package br.com.stocknex.componentes.controller;

import br.com.stocknex.componentes.etiqueta.EtiquetaService;
import br.com.stocknex.componentes.etiqueta.EtiquetaService.Conteudo;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// Etiquetas com QR code e código de barras:
//   /etiquetas/opcoes?ids=1&ids=2   escolher formato, conteúdo e cópias
//   /etiquetas/imprimir?...         folha pronta para imprimir
@Controller
@RequestMapping("/etiquetas")
public class EtiquetaController {
    // Tamanhos permitidos para impressora térmica (largura x altura em mm). Só estes valores chegam ao CSS.
    private static final Map<String, int[]> TAMANHOS_TERMICA = Map.of(
            "40x25", new int[]{40, 25},
            "50x30", new int[]{50, 30},
            "60x40", new int[]{60, 40});

    private final EtiquetaService service;

    public EtiquetaController(EtiquetaService service) {
        this.service = service;
    }

    @GetMapping("/opcoes")
    public String opcoes(@RequestParam(required = false) List<Long> ids, Model model, RedirectAttributes redirect) {
        try {
            model.addAttribute("componentes", service.selecionados(ids));
            // Endereço atual do sistema; para o celular, troque "localhost" pelo IP do computador na rede
            model.addAttribute("enderecoSugerido", ServletUriComponentsBuilder.fromCurrentContextPath().build().toUriString());
            model.addAttribute("tamanhos", TAMANHOS_TERMICA.keySet().stream().sorted().toList());
            return "etiquetas/opcoes";
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
            return "redirect:/componentes";
        }
    }

    @GetMapping("/imprimir")
    public String imprimir(@RequestParam(required = false) List<Long> ids,
                           @RequestParam(defaultValue = "A4") String formato,
                           @RequestParam(defaultValue = "AMBOS") String conteudo,
                           @RequestParam(defaultValue = "1") String copias,
                           @RequestParam(defaultValue = "50x30") String tamanho,
                           @RequestParam(required = false) String endereco,
                           Model model, RedirectAttributes redirect) {
        try {
            boolean termica = "TERMICA".equals(formato);
            if (!termica && !"A4".equals(formato)) throw new IllegalArgumentException("Escolha o formato A4 ou térmica.");
            int[] medidas = TAMANHOS_TERMICA.get(tamanho);
            if (termica && medidas == null) throw new IllegalArgumentException("Escolha um dos tamanhos de etiqueta da lista.");

            model.addAttribute("etiquetas", service.montar(ids, lerConteudo(conteudo), lerCopias(copias), endereco));
            model.addAttribute("termica", termica);
            model.addAttribute("largura", medidas == null ? 0 : medidas[0]);
            model.addAttribute("altura", medidas == null ? 0 : medidas[1]);
            model.addAttribute("conteudo", conteudo);
            model.addAttribute("voltar", "/etiquetas/opcoes?" + parametrosDeIds(ids));
            return "etiquetas/imprimir";
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
            return ids == null || ids.isEmpty() ? "redirect:/componentes"
                    : "redirect:/etiquetas/opcoes?" + parametrosDeIds(ids);
        }
    }

    private Conteudo lerConteudo(String texto) {
        try {
            return Conteudo.valueOf(texto);
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Escolha QR code, código de barras ou os dois.");
        }
    }

    private int lerCopias(String texto) {
        try {
            return Integer.parseInt(texto.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Informe as cópias com número inteiro (de 1 a " + EtiquetaService.LIMITE_COPIAS + ").");
        }
    }

    private String parametrosDeIds(List<Long> ids) {
        return ids == null ? "" : ids.stream().map(id -> "ids=" + id).collect(Collectors.joining("&"));
    }
}