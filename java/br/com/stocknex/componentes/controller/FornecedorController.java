package br.com.stocknex.componentes.controller;

import br.com.stocknex.componentes.model.Fornecedor;
import br.com.stocknex.componentes.repository.ComponenteFornecedorRepository;
import br.com.stocknex.componentes.repository.FornecedorRepository;
import br.com.stocknex.componentes.service.ContagemUtil;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// CRUD de fornecedores
@Controller
@RequestMapping("/fornecedores")
public class FornecedorController {
    private final FornecedorRepository repository;
    private final ComponenteFornecedorRepository vinculoRepository;

    public FornecedorController(FornecedorRepository repository, ComponenteFornecedorRepository vinculoRepository) {
        this.repository = repository;
        this.vinculoRepository = vinculoRepository;
    }

    @GetMapping
    public String listar(Model model) {
        model.addAttribute("fornecedores", repository.findAllByOrderByNomeAsc());
        model.addAttribute("quantidades", ContagemUtil.paraMapa(vinculoRepository.contarPorFornecedor()));
        return "fornecedores/lista";
    }

    @GetMapping("/novo")
    public String novo(Model model) {
        model.addAttribute("fornecedor", new Fornecedor());
        model.addAttribute("titulo", "Novo fornecedor");
        return "fornecedores/formulario";
    }

    @PostMapping("/salvar")
    public String salvar(@Valid @ModelAttribute Fornecedor fornecedor, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        if (!result.hasFieldErrors("nome")) {
            fornecedor.setNome(fornecedor.getNome().trim());
            boolean duplicado = fornecedor.getId() == null
                    ? repository.existsByNomeIgnoreCase(fornecedor.getNome())
                    : repository.existsByNomeIgnoreCaseAndIdNot(fornecedor.getNome(), fornecedor.getId());
            if (duplicado) result.rejectValue("nome", "nome.duplicado", "Já existe um fornecedor com este nome.");
        }

        if (result.hasErrors()) {
            model.addAttribute("titulo", fornecedor.getId() == null ? "Novo fornecedor" : "Editar fornecedor");
            return "fornecedores/formulario";
        }

        repository.save(fornecedor);
        redirect.addFlashAttribute("sucesso", "Fornecedor salvo com sucesso!");
        return "redirect:/fornecedores";
    }

    @GetMapping("/editar/{id}")
    public String editar(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        return repository.findById(id).map(fornecedor -> {
            model.addAttribute("fornecedor", fornecedor);
            model.addAttribute("titulo", "Editar fornecedor");
            return "fornecedores/formulario";
        }).orElseGet(() -> {
            redirect.addFlashAttribute("erro", "Fornecedor não encontrado.");
            return "redirect:/fornecedores";
        });
    }

    @PostMapping("/excluir/{id}")
    public String excluir(@PathVariable Long id, RedirectAttributes redirect) {
        if (!repository.existsById(id)) {
            redirect.addFlashAttribute("erro", "Fornecedor não encontrado.");
            return "redirect:/fornecedores";
        }

        // Fornecedor vinculado a componentes não pode ser excluído
        long emUso = vinculoRepository.countByFornecedorId(id);
        if (emUso > 0) {
            redirect.addFlashAttribute("erro", "Não é possível excluir: " + emUso
                    + " componente(s) usam este fornecedor. Remova os vínculos antes.");
            return "redirect:/fornecedores";
        }

        try {
            repository.deleteById(id);
            redirect.addFlashAttribute("sucesso", "Fornecedor excluído.");
        } catch (DataIntegrityViolationException e) {
            redirect.addFlashAttribute("erro", "Não é possível excluir: este fornecedor está em uso.");
        }
        return "redirect:/fornecedores";
    }
}
