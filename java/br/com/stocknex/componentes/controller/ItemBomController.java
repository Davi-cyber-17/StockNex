package br.com.stocknex.componentes.controller;

import br.com.stocknex.componentes.service.BomService;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// Itens da lista de materiais de um produto (adicionar, mudar a quantidade e remover).
// Todas as ações voltam para a tela da BOM com uma mensagem de sucesso ou de erro.
@Controller
@RequestMapping("/produtos/{produtoId}/itens")
public class ItemBomController {
    private final BomService bomService;

    public ItemBomController(BomService bomService) {
        this.bomService = bomService;
    }

    @PostMapping("/adicionar")
    public String adicionar(@PathVariable Long produtoId,
                            @RequestParam(required = false) Long componenteId,
                            @RequestParam(required = false) String quantidade,
                            RedirectAttributes redirect) {
        try {
            if (componenteId == null) throw new IllegalArgumentException("Escolha o componente.");
            bomService.adicionarItem(produtoId, componenteId, lerQuantidade(quantidade));
            redirect.addFlashAttribute("sucesso", "Item adicionado à BOM.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
        }
        return voltar(produtoId);
    }

    @PostMapping("/atualizar/{itemId}")
    public String atualizar(@PathVariable Long produtoId, @PathVariable Long itemId,
                            @RequestParam(required = false) String quantidade,
                            RedirectAttributes redirect) {
        try {
            bomService.atualizarItem(produtoId, itemId, lerQuantidade(quantidade));
            redirect.addFlashAttribute("sucesso", "Quantidade atualizada.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
        }
        return voltar(produtoId);
    }

    @PostMapping("/remover/{itemId}")
    public String remover(@PathVariable Long produtoId, @PathVariable Long itemId,
                          RedirectAttributes redirect) {
        try {
            bomService.removerItem(produtoId, itemId);
            redirect.addFlashAttribute("sucesso", "Item removido da BOM.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
        }
        return voltar(produtoId);
    }

    private String voltar(Long produtoId) {
        return "redirect:/produtos/" + produtoId;
    }

    // A quantidade é um número inteiro; vazio ou texto vira mensagem de erro (nunca erro 500)
    private Integer lerQuantidade(String texto) {
        try {
            return Integer.valueOf(texto == null ? "" : texto.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Informe a quantidade por unidade com número inteiro (ex.: 2).");
        }
    }
}
