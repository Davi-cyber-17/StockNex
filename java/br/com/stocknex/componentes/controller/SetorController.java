package br.com.stocknex.componentes.controller;

import br.com.stocknex.componentes.model.Setor;
import br.com.stocknex.componentes.repository.EstanteRepository;
import br.com.stocknex.componentes.repository.SetorRepository;
import br.com.stocknex.componentes.service.ContagemUtil;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// CRUD de setores do almoxarifado
@Controller
@RequestMapping("/setores")
public class SetorController {
    private final SetorRepository repository;
    private final EstanteRepository estanteRepository;

    public SetorController(SetorRepository repository, EstanteRepository estanteRepository) {
        this.repository = repository;
        this.estanteRepository = estanteRepository;
    }

    @GetMapping
    public String listar(Model model) {
        model.addAttribute("setores", repository.findAllByOrderByNomeAsc());
        model.addAttribute("quantidades", ContagemUtil.paraMapa(estanteRepository.contarPorSetor()));
        return "setores/lista";
    }

    @GetMapping("/novo")
    public String novo(Model model) {
        model.addAttribute("setor", new Setor());
        model.addAttribute("titulo", "Novo setor");
        return "setores/formulario";
    }

    @PostMapping("/salvar")
    public String salvar(@Valid @ModelAttribute Setor setor, BindingResult result,
                         Model model, RedirectAttributes redirect) {
        if (!result.hasFieldErrors("nome")) {
            setor.setNome(setor.getNome().trim());
            boolean duplicado = setor.getId() == null
                    ? repository.existsByNomeIgnoreCase(setor.getNome())
                    : repository.existsByNomeIgnoreCaseAndIdNot(setor.getNome(), setor.getId());
            if (duplicado) result.rejectValue("nome", "nome.duplicado", "Já existe um setor com este nome.");
        }

        if (result.hasErrors()) {
            model.addAttribute("titulo", setor.getId() == null ? "Novo setor" : "Editar setor");
            return "setores/formulario";
        }

        repository.save(setor);
        redirect.addFlashAttribute("sucesso", "Setor salvo com sucesso!");
        return "redirect:/setores";
    }

    @GetMapping("/editar/{id}")
    public String editar(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        return repository.findById(id).map(setor -> {
            model.addAttribute("setor", setor);
            model.addAttribute("titulo", "Editar setor");
            return "setores/formulario";
        }).orElseGet(() -> {
            redirect.addFlashAttribute("erro", "Setor não encontrado.");
            return "redirect:/setores";
        });
    }

    @PostMapping("/excluir/{id}")
    public String excluir(@PathVariable Long id, RedirectAttributes redirect) {
        if (!repository.existsById(id)) {
            redirect.addFlashAttribute("erro", "Setor não encontrado.");
            return "redirect:/setores";
        }

        // Setor com estantes não pode ser excluído (nunca apagamos em cascata)
        long emUso = estanteRepository.countBySetorId(id);
        if (emUso > 0) {
            redirect.addFlashAttribute("erro", "Não é possível excluir: " + emUso
                    + " estante(s) pertencem a este setor. Exclua ou mude as estantes antes.");
            return "redirect:/setores";
        }

        try {
            repository.deleteById(id);
            redirect.addFlashAttribute("sucesso", "Setor excluído.");
        } catch (DataIntegrityViolationException e) {
            redirect.addFlashAttribute("erro", "Não é possível excluir: este setor está em uso.");
        }
        return "redirect:/setores";
    }
}