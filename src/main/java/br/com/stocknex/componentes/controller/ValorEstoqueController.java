package br.com.stocknex.componentes.controller;

import br.com.stocknex.componentes.service.ValorEstoqueService;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

// Tela do valor total em estoque (quantidade x preço de cada componente)
@Controller
@RequestMapping("/valor-estoque")
public class ValorEstoqueController {
    private final ValorEstoqueService service;

    public ValorEstoqueController(ValorEstoqueService service) {
        this.service = service;
    }

    @GetMapping
    public String listar(Model model) {
        model.addAttribute("resumo", service.calcular());
        return "valor-estoque/lista";
    }
}
