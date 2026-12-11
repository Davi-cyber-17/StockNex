package br.com.stocknex.componentes.controller;

import br.com.stocknex.componentes.model.Categoria;
import br.com.stocknex.componentes.repository.CategoriaRepository;
import br.com.stocknex.componentes.repository.ComponenteRepository;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.HashMap;
import java.util.Map;

// CRUD de categorias de componentes
@Controller
@RequestMapping("/categorias")
public class CategoriaController {
    private final CategoriaRepository repository;
    private final ComponenteRepository componenteRepository;

    public CategoriaController(CategoriaRepository repository, ComponenteRepository componenteRepository) {
        this.repository = repository;
        this.componenteRepository = componenteRepository;
    }

    @GetMapping
    public String listar(Model model) {
        // Uma única consulta traz a quantidade de componentes de todas as categorias
        Map<Long, Long> quantidades = new HashMap<>();
        for (Object[] linha : componenteRepository.contarPorCategoria()) {
            quantidades.put((Long) linha[0], (Long) linha[1]);
        }
        model.addAttribute("categorias", repository.findAllByOrderByNomeAsc());
        model.addAttribute("quantidades", quantidades);
        return "categorias/lista";
    }

    @GetMapping("/novo")
    public String novo(Model model) {
        model.addAttribute("categoria", new Categoria());
        model.addAttribute("titulo", "Nova categoria");
        return "categorias/formulario";
    }

    @PostMapping("/salvar")
    public String salvar(@Valid @ModelAttribute Categoria categoria, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        if (!result.hasFieldErrors("nome")) {
            categoria.setNome(categoria.getNome().trim());
            boolean duplicada = categoria.getId() == null
                    ? repository.existsByNomeIgnoreCase(categoria.getNome())
                    : repository.existsByNomeIgnoreCaseAndIdNot(categoria.getNome(), categoria.getId());
            if (duplicada) result.rejectValue("nome", "nome.duplicado", "Já existe uma categoria com este nome.");
        }

        if (result.hasErrors()) {
            model.addAttribute("titulo", categoria.getId() == null ? "Nova categoria" : "Editar categoria");
            return "categorias/formulario";
        }

        repository.save(categoria);
        redirect.addFlashAttribute("sucesso", "Categoria salva com sucesso!");
        return "redirect:/categorias";
    }

    @GetMapping("/editar/{id}")
    public String editar(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        return repository.findById(id).map(categoria -> {
            model.addAttribute("categoria", categoria);
            model.addAttribute("titulo", "Editar categoria");
            return "categorias/formulario";
        }).orElseGet(() -> {
            redirect.addFlashAttribute("erro", "Categoria não encontrada.");
            return "redirect:/categorias";
        });
    }

    @PostMapping("/excluir/{id}")
    public String excluir(@PathVariable Long id, RedirectAttributes redirect) {
        if (!repository.existsById(id)) {
            redirect.addFlashAttribute("erro", "Categoria não encontrada.");
            return "redirect:/categorias";
        }

        // Categoria em uso não pode ser excluída (nunca apagamos componentes em cascata)
        long emUso = componenteRepository.countByCategoriaId(id);
        if (emUso > 0) {
            redirect.addFlashAttribute("erro", "Não é possível excluir: " + emUso
                    + " componente(s) usam esta categoria. Mude a categoria deles antes de excluir.");
            return "redirect:/categorias";
        }

        try {
            repository.deleteById(id);
            redirect.addFlashAttribute("sucesso", "Categoria excluída.");
        } catch (DataIntegrityViolationException e) {
            // Segurança extra: alguém pode ter vinculado um componente neste instante
            redirect.addFlashAttribute("erro", "Não é possível excluir: esta categoria está em uso.");
        }
        return "redirect:/categorias";
    }
}