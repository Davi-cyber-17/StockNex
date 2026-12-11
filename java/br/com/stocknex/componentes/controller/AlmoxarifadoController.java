package br.com.stocknex.componentes.controller;

import br.com.stocknex.componentes.service.MapaAlmoxarifadoService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

// Mapa visual do almoxarifado: setores, estantes, prateleiras e gavetas com seus componentes
@Controller
@RequestMapping("/almoxarifado")
public class AlmoxarifadoController {
    private final MapaAlmoxarifadoService mapaService;

    public AlmoxarifadoController(MapaAlmoxarifadoService mapaService) {
        this.mapaService = mapaService;
    }

    @GetMapping
    public String mapa(Model model) {
        model.addAttribute("setores", mapaService.montar());
        model.addAttribute("semGaveta", mapaService.contarSemGaveta());
        return "almoxarifado/mapa";
    }
}