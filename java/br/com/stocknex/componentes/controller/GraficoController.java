package br.com.stocknex.componentes.controller;

import br.com.stocknex.componentes.service.GraficoService;
import br.com.stocknex.componentes.service.GraficoService.Ponto;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import java.util.List;

// Tela dos gráficos (/graficos) e os endpoints JSON que alimentam o Chart.js
@Controller
@RequestMapping("/graficos")
public class GraficoController {
    private final GraficoService service;

    public GraficoController(GraficoService service) {
        this.service = service;
    }

    @GetMapping
    public String graficos() {
        return "graficos/graficos";
    }

    @GetMapping("/dados/estoque-por-categoria")
    @ResponseBody
    public List<Ponto> estoquePorCategoria() {
        return service.estoquePorCategoria();
    }

    @GetMapping("/dados/mais-movimentados")
    @ResponseBody
    public List<Ponto> maisMovimentados(@RequestParam(defaultValue = "90") int dias) {
        return service.maisMovimentados(dias);
    }

    @GetMapping("/dados/consumo-mensal")
    @ResponseBody
    public List<Ponto> consumoMensal(@RequestParam(defaultValue = "12") int meses) {
        return service.consumoMensal(meses);
    }
}
