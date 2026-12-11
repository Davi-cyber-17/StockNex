package br.com.stocknex.componentes.controller;

import br.com.stocknex.componentes.model.Componente;
import br.com.stocknex.componentes.repository.CategoriaRepository;
import br.com.stocknex.componentes.repository.GavetaRepository;
import br.com.stocknex.componentes.service.AcaoLoteService;
import br.com.stocknex.componentes.service.AcaoLoteService.Bloqueado;
import br.com.stocknex.componentes.service.AcaoLoteService.Resultado;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.List;

// Ações em lote na lista de componentes, em duas etapas:
//   1) /confirmar: mostra o que será feito (e, na exclusão, o que ficaria bloqueado);
//   2) /executar: aplica a ação e volta para a lista com o resumo do resultado.
@Controller
@RequestMapping("/componentes/lote")
public class ComponenteLoteController {
    private final AcaoLoteService service;
    private final CategoriaRepository categoriaRepository;
    private final GavetaRepository gavetaRepository;

    public ComponenteLoteController(AcaoLoteService service, CategoriaRepository categoriaRepository,
                                    GavetaRepository gavetaRepository) {
        this.service = service;
        this.categoriaRepository = categoriaRepository;
        this.gavetaRepository = gavetaRepository;
    }

    @PostMapping("/confirmar")
    public String confirmar(@RequestParam(required = false) List<Long> ids,
                            @RequestParam(required = false) String acao,
                            Model model, RedirectAttributes redirect) {
        try {
            if (!acaoValida(acao)) throw new IllegalArgumentException("Escolha uma ação em lote.");
            montarConfirmacao(model, ids, acao);
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
            return "redirect:/componentes";
        }
        return "componentes/lote-confirmacao";
    }

    @PostMapping("/executar")
    public String executar(@RequestParam(required = false) List<Long> ids,
                           @RequestParam(required = false) String acao,
                           @RequestParam(required = false) Long categoriaId,
                           @RequestParam(required = false) Long gavetaId,
                           @RequestParam(required = false) String localizacao,
                           Model model, RedirectAttributes redirect) {
        try {
            if (!acaoValida(acao)) throw new IllegalArgumentException("Escolha uma ação em lote.");
            service.validarSelecao(ids);
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
            return "redirect:/componentes";
        }

        try {
            Resultado resultado = switch (acao) {
                case "categoria" -> {
                    if (categoriaId == null) throw new IllegalArgumentException("Escolha a nova categoria.");
                    // valor 0 = "Sem categoria" (remove a categoria)
                    yield service.mudarCategoria(ids, categoriaId == 0 ? null : categoriaId);
                }
                case "local" -> service.mudarLocal(ids, gavetaId, localizacao);
                default -> service.excluir(ids);
            };
            redirect.addFlashAttribute("resultadoLote", resultado);
            return "redirect:/componentes";
        } catch (IllegalArgumentException e) {
            // Dados da ação incompletos: volta para a confirmação, mantendo a seleção
            montarConfirmacao(model, ids, acao);
            model.addAttribute("erro", e.getMessage());
            return "componentes/lote-confirmacao";
        }
    }

    private boolean acaoValida(String acao) {
        return "local".equals(acao) || "categoria".equals(acao) || "excluir".equals(acao);
    }

    // Dados da tela de confirmação
    private void montarConfirmacao(Model model, List<Long> ids, String acao) {
        List<Componente> componentes = service.carregar(ids);
        model.addAttribute("acao", acao);
        model.addAttribute("componentes", componentes);
        if ("excluir".equals(acao)) {
            List<Bloqueado> bloqueados = service.bloqueiosDaExclusao(ids);
            model.addAttribute("bloqueados", bloqueados);
            // "—" marca os ids que nem existem mais; esses não estão na lista de componentes
            long bloqueadosExistentes = bloqueados.stream().filter(b -> !"—".equals(b.codigo())).count();
            model.addAttribute("livres", componentes.size() - bloqueadosExistentes);
        } else if ("categoria".equals(acao)) {
            model.addAttribute("categorias", categoriaRepository.findAllByOrderByNomeAsc());
        } else {
            model.addAttribute("gavetas", gavetaRepository.listarComCaminho());
        }
    }
}
