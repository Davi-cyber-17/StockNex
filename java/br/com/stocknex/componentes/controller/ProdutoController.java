package br.com.stocknex.componentes.controller;

import br.com.stocknex.componentes.model.Componente;
import br.com.stocknex.componentes.model.ItemBom;
import br.com.stocknex.componentes.model.Produto;
import br.com.stocknex.componentes.repository.ComponenteRepository;
import br.com.stocknex.componentes.repository.ItemBomRepository;
import br.com.stocknex.componentes.repository.ProdutoRepository;
import br.com.stocknex.componentes.service.BomService;
import br.com.stocknex.componentes.service.BomService.Calculo;
import br.com.stocknex.componentes.service.MontagemService;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Produtos e a tela da lista de materiais (BOM), incluindo a ação "montar N unidades"
@Controller
@RequestMapping("/produtos")
public class ProdutoController {
    private final ProdutoRepository repository;
    private final ItemBomRepository itemRepository;
    private final ComponenteRepository componenteRepository;
    private final BomService bomService;
    private final MontagemService montagemService;

    public ProdutoController(ProdutoRepository repository, ItemBomRepository itemRepository,
                             ComponenteRepository componenteRepository, BomService bomService,
                             MontagemService montagemService) {
        this.repository = repository;
        this.itemRepository = itemRepository;
        this.componenteRepository = componenteRepository;
        this.bomService = bomService;
        this.montagemService = montagemService;
    }

    @GetMapping
    public String listar(Model model) {
        // Uma consulta traz os itens de todos os produtos; agrupamos por produto e calculamos
        Map<Long, List<ItemBom>> itensPorProduto = new LinkedHashMap<>();
        for (ItemBom item : itemRepository.listarTodosComComponente()) {
            itensPorProduto.computeIfAbsent(item.getProduto().getId(), id -> new ArrayList<>()).add(item);
        }
        Map<Long, Calculo> calculos = new HashMap<>();
        itensPorProduto.forEach((produtoId, itens) -> calculos.put(produtoId, bomService.calcular(itens)));

        model.addAttribute("produtos", repository.findAllByOrderByNomeAsc());
        model.addAttribute("calculos", calculos);
        return "produtos/lista";
    }

    @GetMapping("/novo")
    public String novo(Model model) {
        model.addAttribute("produto", new Produto());
        model.addAttribute("titulo", "Novo produto");
        return "produtos/formulario";
    }

    @PostMapping("/salvar")
    public String salvar(@Valid @ModelAttribute Produto produto, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        if (!result.hasFieldErrors("nome")) {
            produto.setNome(produto.getNome().trim());
            boolean duplicado = produto.getId() == null
                    ? repository.existsByNomeIgnoreCase(produto.getNome())
                    : repository.existsByNomeIgnoreCaseAndIdNot(produto.getNome(), produto.getId());
            if (duplicado) result.rejectValue("nome", "nome.duplicado", "Já existe um produto com este nome.");
        }

        if (result.hasErrors()) {
            model.addAttribute("titulo", produto.getId() == null ? "Novo produto" : "Editar produto");
            return "produtos/formulario";
        }

        repository.save(produto);
        redirect.addFlashAttribute("sucesso", "Produto salvo com sucesso! Clique em \"BOM\" para cadastrar os itens.");
        return "redirect:/produtos";
    }

    @GetMapping("/editar/{id}")
    public String editar(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        return repository.findById(id).map(produto -> {
            model.addAttribute("produto", produto);
            model.addAttribute("titulo", "Editar produto");
            return "produtos/formulario";
        }).orElseGet(() -> {
            redirect.addFlashAttribute("erro", "Produto não encontrado.");
            return "redirect:/produtos";
        });
    }

    // Tela da BOM: itens, cálculo de montagem, formulário de itens e ação de montar
    @GetMapping("/{id}")
    public String bom(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        return repository.findById(id).map(produto -> {
            Calculo calculo = bomService.calcularDoProduto(id);

            // O select de componentes não mostra os que já estão na BOM
            Set<Long> jaNaBom = new HashSet<>();
            calculo.itens().forEach(i -> jaNaBom.add(i.item().getComponente().getId()));
            List<Componente> disponiveis = componenteRepository.findAll(Sort.by("codigo")).stream()
                    .filter(c -> !jaNaBom.contains(c.getId())).toList();

            model.addAttribute("produto", produto);
            model.addAttribute("calculo", calculo);
            model.addAttribute("componentes", disponiveis);
            return "produtos/bom";
        }).orElseGet(() -> {
            redirect.addFlashAttribute("erro", "Produto não encontrado.");
            return "redirect:/produtos";
        });
    }

    @PostMapping("/{id}/montar")
    public String montar(@PathVariable Long id, @RequestParam(required = false) String unidades,
                         RedirectAttributes redirect) {
        try {
            Produto produto = repository.findById(id)
                    .orElseThrow(() -> new IllegalArgumentException("Produto não encontrado."));
            int quantidade = lerUnidades(unidades);
            montagemService.montar(produto, quantidade);
            redirect.addFlashAttribute("sucesso", "Montagem concluída: " + quantidade + " unidade(s) de "
                    + produto.getNome() + ". O estoque dos componentes foi baixado.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/produtos/" + id;
    }

    @PostMapping("/excluir/{id}")
    public String excluir(@PathVariable Long id, RedirectAttributes redirect) {
        if (!repository.existsById(id)) {
            redirect.addFlashAttribute("erro", "Produto não encontrado.");
            return "redirect:/produtos";
        }

        // Produto com itens na BOM não é excluído (nunca apagamos em cascata)
        long itens = itemRepository.countByProdutoId(id);
        if (itens > 0) {
            redirect.addFlashAttribute("erro", "Não é possível excluir: este produto tem " + itens
                    + " item(ns) na BOM. Remova os itens antes.");
            return "redirect:/produtos";
        }

        try {
            repository.deleteById(id);
            redirect.addFlashAttribute("sucesso", "Produto excluído.");
        } catch (DataIntegrityViolationException e) {
            redirect.addFlashAttribute("erro", "Não é possível excluir: este produto está em uso.");
        }
        return "redirect:/produtos";
    }

    private int lerUnidades(String texto) {
        try {
            return Integer.parseInt(texto == null ? "" : texto.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Informe a quantidade de unidades com número inteiro (ex.: 10).");
        }
    }
}
