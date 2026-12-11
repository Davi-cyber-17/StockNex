package br.com.stocknex.componentes.controller;

import br.com.stocknex.componentes.model.Gaveta;
import br.com.stocknex.componentes.repository.ComponenteRepository;
import br.com.stocknex.componentes.repository.GavetaRepository;
import br.com.stocknex.componentes.repository.PrateleiraRepository;
import br.com.stocknex.componentes.service.ContagemUtil;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// CRUD de gavetas do almoxarifado
@Controller
@RequestMapping("/gavetas")
public class GavetaController {
    private final GavetaRepository repository;
    private final PrateleiraRepository prateleiraRepository;
    private final ComponenteRepository componenteRepository;

    public GavetaController(GavetaRepository repository, PrateleiraRepository prateleiraRepository,
                            ComponenteRepository componenteRepository) {
        this.repository = repository;
        this.prateleiraRepository = prateleiraRepository;
        this.componenteRepository = componenteRepository;
    }

    @GetMapping
    public String listar(Model model) {
        model.addAttribute("gavetas", repository.listarComCaminho());
        model.addAttribute("quantidades", ContagemUtil.paraMapa(componenteRepository.contarPorGaveta()));
        return "gavetas/lista";
    }

    @GetMapping("/novo")
    public String novo(Model model) {
        model.addAttribute("gaveta", new Gaveta());
        model.addAttribute("titulo", "Nova gaveta");
        carregarOpcoes(model);
        return "gavetas/formulario";
    }

    @PostMapping("/salvar")
    public String salvar(@Valid @ModelAttribute Gaveta gaveta, BindingResult result,
                         @RequestParam(required = false) Long prateleiraId,
                         Model model, RedirectAttributes redirect) {
        // O pai vem do <select>; é obrigatório
        gaveta.setPrateleira(prateleiraId == null ? null : prateleiraRepository.findById(prateleiraId).orElse(null));
        if (gaveta.getPrateleira() == null) {
            result.rejectValue("prateleira", "prateleira.obrigatorio", "Escolha a prateleira.");
        }

        // O nome não pode se repetir dentro do mesmo pai
        if (!result.hasFieldErrors("nome") && gaveta.getPrateleira() != null) {
            gaveta.setNome(gaveta.getNome().trim());
            Long paiId = gaveta.getPrateleira().getId();
            boolean duplicada = gaveta.getId() == null
                    ? repository.existsByPrateleiraIdAndNomeIgnoreCase(paiId, gaveta.getNome())
                    : repository.existsByPrateleiraIdAndNomeIgnoreCaseAndIdNot(paiId, gaveta.getNome(), gaveta.getId());
            if (duplicada) result.rejectValue("nome", "nome.duplicado", "Já existe uma gaveta com este nome nesta prateleira.");
        }

        if (result.hasErrors()) {
            model.addAttribute("titulo", gaveta.getId() == null ? "Nova gaveta" : "Editar gaveta");
            carregarOpcoes(model);
            return "gavetas/formulario";
        }

        repository.save(gaveta);
        redirect.addFlashAttribute("sucesso", "Gaveta salva com sucesso!");
        return "redirect:/gavetas";
    }

    @GetMapping("/editar/{id}")
    public String editar(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        return repository.findById(id).map(gaveta -> {
            model.addAttribute("gaveta", gaveta);
            model.addAttribute("titulo", "Editar gaveta");
            carregarOpcoes(model);
            return "gavetas/formulario";
        }).orElseGet(() -> {
            redirect.addFlashAttribute("erro", "Gaveta não encontrada.");
            return "redirect:/gavetas";
        });
    }

    @PostMapping("/excluir/{id}")
    public String excluir(@PathVariable Long id, RedirectAttributes redirect) {
        if (!repository.existsById(id)) {
            redirect.addFlashAttribute("erro", "Gaveta não encontrada.");
            return "redirect:/gavetas";
        }

        // Não exclui se houver itens abaixo (nunca apagamos em cascata)
        long emUso = componenteRepository.countByGavetaId(id);
        if (emUso > 0) {
            redirect.addFlashAttribute("erro", "Não é possível excluir: " + emUso
                    + " componente(s) estão nesta gaveta. Mude a gaveta deles antes de excluir.");
            return "redirect:/gavetas";
        }

        try {
            repository.deleteById(id);
            redirect.addFlashAttribute("sucesso", "Gaveta excluída.");
        } catch (DataIntegrityViolationException e) {
            redirect.addFlashAttribute("erro", "Não é possível excluir: esta gaveta está em uso.");
        }
        return "redirect:/gavetas";
    }

    // Opções do <select> do pai
    private void carregarOpcoes(Model model) {
        model.addAttribute("prateleiras", prateleiraRepository.listarComCaminho());
    }
}