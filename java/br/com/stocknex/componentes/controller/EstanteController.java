package br.com.stocknex.componentes.controller;

import br.com.stocknex.componentes.model.Estante;
import br.com.stocknex.componentes.repository.PrateleiraRepository;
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

// CRUD de estantes do almoxarifado
@Controller
@RequestMapping("/estantes")
public class EstanteController {
    private final EstanteRepository repository;
    private final SetorRepository setorRepository;
    private final PrateleiraRepository prateleiraRepository;

    public EstanteController(EstanteRepository repository, SetorRepository setorRepository,
                             PrateleiraRepository prateleiraRepository) {
        this.repository = repository;
        this.setorRepository = setorRepository;
        this.prateleiraRepository = prateleiraRepository;
    }

    @GetMapping
    public String listar(Model model) {
        model.addAttribute("estantes", repository.listarComCaminho());
        model.addAttribute("quantidades", ContagemUtil.paraMapa(prateleiraRepository.contarPorEstante()));
        return "estantes/lista";
    }

    @GetMapping("/novo")
    public String novo(Model model) {
        model.addAttribute("estante", new Estante());
        model.addAttribute("titulo", "Nova estante");
        carregarOpcoes(model);
        return "estantes/formulario";
    }

    @PostMapping("/salvar")
    public String salvar(@Valid @ModelAttribute Estante estante, BindingResult result,
                         @RequestParam(required = false) Long setorId,
                         Model model, RedirectAttributes redirect) {
        // O pai vem do <select>; é obrigatório
        estante.setSetor(setorId == null ? null : setorRepository.findById(setorId).orElse(null));
        if (estante.getSetor() == null) {
            result.rejectValue("setor", "setor.obrigatorio", "Escolha o setor.");
        }

        // O nome não pode se repetir dentro do mesmo pai
        if (!result.hasFieldErrors("nome") && estante.getSetor() != null) {
            estante.setNome(estante.getNome().trim());
            Long paiId = estante.getSetor().getId();
            boolean duplicada = estante.getId() == null
                    ? repository.existsBySetorIdAndNomeIgnoreCase(paiId, estante.getNome())
                    : repository.existsBySetorIdAndNomeIgnoreCaseAndIdNot(paiId, estante.getNome(), estante.getId());
            if (duplicada) result.rejectValue("nome", "nome.duplicado", "Já existe uma estante com este nome neste setor.");
        }

        if (result.hasErrors()) {
            model.addAttribute("titulo", estante.getId() == null ? "Nova estante" : "Editar estante");
            carregarOpcoes(model);
            return "estantes/formulario";
        }

        repository.save(estante);
        redirect.addFlashAttribute("sucesso", "Estante salva com sucesso!");
        return "redirect:/estantes";
    }

    @GetMapping("/editar/{id}")
    public String editar(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        return repository.findById(id).map(estante -> {
            model.addAttribute("estante", estante);
            model.addAttribute("titulo", "Editar estante");
            carregarOpcoes(model);
            return "estantes/formulario";
        }).orElseGet(() -> {
            redirect.addFlashAttribute("erro", "Estante não encontrada.");
            return "redirect:/estantes";
        });
    }

    @PostMapping("/excluir/{id}")
    public String excluir(@PathVariable Long id, RedirectAttributes redirect) {
        if (!repository.existsById(id)) {
            redirect.addFlashAttribute("erro", "Estante não encontrada.");
            return "redirect:/estantes";
        }

        // Não exclui se houver itens abaixo (nunca apagamos em cascata)
        long emUso = prateleiraRepository.countByEstanteId(id);
        if (emUso > 0) {
            redirect.addFlashAttribute("erro", "Não é possível excluir: " + emUso
                    + " prateleira(s) pertencem a esta estante. Exclua ou mude as prateleiras antes.");
            return "redirect:/estantes";
        }

        try {
            repository.deleteById(id);
            redirect.addFlashAttribute("sucesso", "Estante excluída.");
        } catch (DataIntegrityViolationException e) {
            redirect.addFlashAttribute("erro", "Não é possível excluir: esta estante está em uso.");
        }
        return "redirect:/estantes";
    }

    // Opções do <select> do pai
    private void carregarOpcoes(Model model) {
        model.addAttribute("setores", setorRepository.findAllByOrderByNomeAsc());
    }
}