package br.com.stocknex.componentes.controller;

import br.com.stocknex.componentes.model.Prateleira;
import br.com.stocknex.componentes.repository.GavetaRepository;
import br.com.stocknex.componentes.repository.PrateleiraRepository;
import br.com.stocknex.componentes.repository.EstanteRepository;
import br.com.stocknex.componentes.service.ContagemUtil;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

// CRUD de prateleiras do almoxarifado
@Controller
@RequestMapping("/prateleiras")
public class PrateleiraController {
    private final PrateleiraRepository repository;
    private final EstanteRepository estanteRepository;
    private final GavetaRepository gavetaRepository;

    public PrateleiraController(PrateleiraRepository repository, EstanteRepository estanteRepository,
                                GavetaRepository gavetaRepository) {
        this.repository = repository;
        this.estanteRepository = estanteRepository;
        this.gavetaRepository = gavetaRepository;
    }

    @GetMapping
    public String listar(Model model) {
        model.addAttribute("prateleiras", repository.listarComCaminho());
        model.addAttribute("quantidades", ContagemUtil.paraMapa(gavetaRepository.contarPorPrateleira()));
        return "prateleiras/lista";
    }

    @GetMapping("/novo")
    public String novo(Model model) {
        model.addAttribute("prateleira", new Prateleira());
        model.addAttribute("titulo", "Nova prateleira");
        carregarOpcoes(model);
        return "prateleiras/formulario";
    }

    @PostMapping("/salvar")
    public String salvar(@Valid @ModelAttribute Prateleira prateleira, BindingResult result,
                         @RequestParam(required = false) Long estanteId,
                         Model model, RedirectAttributes redirect) {
        // O pai vem do <select>; é obrigatório
        prateleira.setEstante(estanteId == null ? null : estanteRepository.findById(estanteId).orElse(null));
        if (prateleira.getEstante() == null) {
            result.rejectValue("estante", "estante.obrigatorio", "Escolha a estante.");
        }

        // O nome não pode se repetir dentro do mesmo pai
        if (!result.hasFieldErrors("nome") && prateleira.getEstante() != null) {
            prateleira.setNome(prateleira.getNome().trim());
            Long paiId = prateleira.getEstante().getId();
            boolean duplicada = prateleira.getId() == null
                    ? repository.existsByEstanteIdAndNomeIgnoreCase(paiId, prateleira.getNome())
                    : repository.existsByEstanteIdAndNomeIgnoreCaseAndIdNot(paiId, prateleira.getNome(), prateleira.getId());
            if (duplicada) result.rejectValue("nome", "nome.duplicado", "Já existe uma prateleira com este nome nesta estante.");
        }

        if (result.hasErrors()) {
            model.addAttribute("titulo", prateleira.getId() == null ? "Nova prateleira" : "Editar prateleira");
            carregarOpcoes(model);
            return "prateleiras/formulario";
        }

        repository.save(prateleira);
        redirect.addFlashAttribute("sucesso", "Prateleira salva com sucesso!");
        return "redirect:/prateleiras";
    }

    @GetMapping("/editar/{id}")
    public String editar(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        return repository.findById(id).map(prateleira -> {
            model.addAttribute("prateleira", prateleira);
            model.addAttribute("titulo", "Editar prateleira");
            carregarOpcoes(model);
            return "prateleiras/formulario";
        }).orElseGet(() -> {
            redirect.addFlashAttribute("erro", "Prateleira não encontrada.");
            return "redirect:/prateleiras";
        });
    }

    @PostMapping("/excluir/{id}")
    public String excluir(@PathVariable Long id, RedirectAttributes redirect) {
        if (!repository.existsById(id)) {
            redirect.addFlashAttribute("erro", "Prateleira não encontrada.");
            return "redirect:/prateleiras";
        }

        // Não exclui se houver itens abaixo (nunca apagamos em cascata)
        long emUso = gavetaRepository.countByPrateleiraId(id);
        if (emUso > 0) {
            redirect.addFlashAttribute("erro", "Não é possível excluir: " + emUso
                    + " gaveta(s) pertencem a esta prateleira. Exclua ou mude as gavetas antes.");
            return "redirect:/prateleiras";
        }

        try {
            repository.deleteById(id);
            redirect.addFlashAttribute("sucesso", "Prateleira excluída.");
        } catch (DataIntegrityViolationException e) {
            redirect.addFlashAttribute("erro", "Não é possível excluir: esta prateleira está em uso.");
        }
        return "redirect:/prateleiras";
    }

    // Opções do <select> do pai
    private void carregarOpcoes(Model model) {
        model.addAttribute("estantes", estanteRepository.listarComCaminho());
    }
}
