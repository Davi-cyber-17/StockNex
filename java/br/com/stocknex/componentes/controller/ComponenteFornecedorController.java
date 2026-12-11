package br.com.stocknex.componentes.controller;

import br.com.stocknex.componentes.model.Componente;
import br.com.stocknex.componentes.model.ComponenteFornecedor;
import br.com.stocknex.componentes.model.Fornecedor;
import br.com.stocknex.componentes.repository.ComponenteRepository;
import br.com.stocknex.componentes.repository.FornecedorRepository;
import br.com.stocknex.componentes.service.ComponenteFornecedorService;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.math.BigDecimal;

// Gestão dos fornecedores de um componente (painel na tela de edição do componente).
// Todas as ações voltam para a tela de edição com uma mensagem de sucesso ou de erro.
@Controller
@RequestMapping("/componentes/{componenteId}/fornecedores")
public class ComponenteFornecedorController {
    private final ComponenteFornecedorService service;
    private final ComponenteRepository componenteRepository;
    private final FornecedorRepository fornecedorRepository;

    public ComponenteFornecedorController(ComponenteFornecedorService service,
                                          ComponenteRepository componenteRepository,
                                          FornecedorRepository fornecedorRepository) {
        this.service = service;
        this.componenteRepository = componenteRepository;
        this.fornecedorRepository = fornecedorRepository;
    }

    @PostMapping("/adicionar")
    public String adicionar(@PathVariable Long componenteId,
                            @RequestParam(required = false) Long fornecedorId,
                            @RequestParam(required = false) String preco,
                            @RequestParam(required = false) String prazoEntregaDias,
                            @RequestParam(required = false) String linkCompra,
                            @RequestParam(defaultValue = "false") boolean preferencial,
                            RedirectAttributes redirect) {
        try {
            Componente componente = componenteRepository.findById(componenteId)
                    .orElseThrow(() -> new IllegalArgumentException("Componente não encontrado."));
            if (fornecedorId == null) throw new IllegalArgumentException("Escolha o fornecedor.");
            Fornecedor fornecedor = fornecedorRepository.findById(fornecedorId)
                    .orElseThrow(() -> new IllegalArgumentException("Fornecedor não encontrado."));

            ComponenteFornecedor vinculo = new ComponenteFornecedor();
            vinculo.setComponente(componente);
            vinculo.setFornecedor(fornecedor);
            vinculo.setPreco(lerPreco(preco));
            vinculo.setPrazoEntregaDias(lerPrazo(prazoEntregaDias));
            vinculo.setLinkCompra(linkCompra);
            vinculo.setPreferencial(preferencial);
            service.vincular(vinculo);
            redirect.addFlashAttribute("sucesso", "Fornecedor vinculado ao componente.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
        }
        return voltar(componenteId);
    }

    @PostMapping("/{vinculoId}/atualizar")
    public String atualizar(@PathVariable Long componenteId, @PathVariable Long vinculoId,
                            @RequestParam(required = false) String preco,
                            @RequestParam(required = false) String prazoEntregaDias,
                            @RequestParam(required = false) String linkCompra,
                            RedirectAttributes redirect) {
        try {
            service.atualizar(componenteId, vinculoId, lerPreco(preco), lerPrazo(prazoEntregaDias), linkCompra);
            redirect.addFlashAttribute("sucesso", "Vínculo atualizado.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
        }
        return voltar(componenteId);
    }

    @PostMapping("/{vinculoId}/preferencial")
    public String tornarPreferencial(@PathVariable Long componenteId, @PathVariable Long vinculoId,
                                     RedirectAttributes redirect) {
        try {
            service.tornarPreferencial(componenteId, vinculoId);
            redirect.addFlashAttribute("sucesso", "Fornecedor preferencial atualizado.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
        }
        return voltar(componenteId);
    }

    @PostMapping("/{vinculoId}/remover")
    public String remover(@PathVariable Long componenteId, @PathVariable Long vinculoId,
                          RedirectAttributes redirect) {
        try {
            service.remover(componenteId, vinculoId);
            redirect.addFlashAttribute("sucesso", "Vínculo removido.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
        }
        return voltar(componenteId);
    }

    // Volta para a tela de edição, já na área de fornecedores
    private String voltar(Long componenteId) {
        return "redirect:/componentes/editar/" + componenteId + "#fornecedores";
    }

    // Aceita vírgula ou ponto (ex.: 0,25 ou 0.25). Vazio = sem preço.
    private BigDecimal lerPreco(String texto) {
        if (texto == null || texto.isBlank()) return null;
        try {
            return new BigDecimal(texto.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Informe um preço válido (ex.: 0,25).");
        }
    }

    private Integer lerPrazo(String texto) {
        if (texto == null || texto.isBlank()) return null;
        try {
            return Integer.valueOf(texto.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Informe o prazo em dias, com número inteiro (ex.: 7).");
        }
    }
}