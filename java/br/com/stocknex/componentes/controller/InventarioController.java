package br.com.stocknex.componentes.controller;

import br.com.stocknex.componentes.model.*;
import br.com.stocknex.componentes.repository.CategoriaRepository;
import br.com.stocknex.componentes.repository.InventarioRepository;
import br.com.stocknex.componentes.repository.ItemInventarioRepository;
import br.com.stocknex.componentes.repository.SetorRepository;
import br.com.stocknex.componentes.service.InventarioService;
import jakarta.validation.Valid;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

// Inventário (contagem física): lista, criação, contagem, divergências, fechamento e cancelamento
@Controller
@RequestMapping("/inventarios")
public class InventarioController {
    private final InventarioService service;
    private final InventarioRepository repository;
    private final ItemInventarioRepository itemRepository;
    private final SetorRepository setorRepository;
    private final CategoriaRepository categoriaRepository;

    public InventarioController(InventarioService service, InventarioRepository repository,
                                ItemInventarioRepository itemRepository, SetorRepository setorRepository,
                                CategoriaRepository categoriaRepository) {
        this.service = service;
        this.repository = repository;
        this.itemRepository = itemRepository;
        this.setorRepository = setorRepository;
        this.categoriaRepository = categoriaRepository;
    }

    @GetMapping
    public String listar(Model model) {
        // Uma consulta traz o total de itens e os já contados de todos os inventários
        Map<Long, Long> totais = new HashMap<>();
        Map<Long, Long> contados = new HashMap<>();
        for (Object[] linha : itemRepository.contagensPorInventario()) {
            totais.put((Long) linha[0], (Long) linha[1]);
            contados.put((Long) linha[0], (Long) linha[2]);
        }
        Set<Long> vencidosIds = service.vencidos().stream().map(Inventario::getId).collect(Collectors.toSet());

        model.addAttribute("inventarios", repository.findAllByOrderByDataPrevistaDescIdDesc());
        model.addAttribute("totais", totais);
        model.addAttribute("contados", contados);
        model.addAttribute("vencidosIds", vencidosIds);
        return "inventarios/lista";
    }

    @GetMapping("/novo")
    public String novo(Model model) {
        Inventario inventario = new Inventario();
        inventario.setTipo(TipoInventario.PONTUAL);
        inventario.setEscopo(EscopoInventario.TODOS);
        inventario.setDataPrevista(LocalDate.now());
        model.addAttribute("inventario", inventario);
        model.addAttribute("titulo", "Novo inventário");
        carregarOpcoes(model);
        return "inventarios/formulario";
    }

    @PostMapping("/salvar")
    public String salvar(@Valid @ModelAttribute Inventario inventario, BindingResult result,
                         @RequestParam(required = false) Long setorId,
                         @RequestParam(required = false) Long categoriaId,
                         Model model, RedirectAttributes redirect) {
        if (!result.hasErrors()) {
            try {
                Inventario criado = service.criar(inventario, setorId, categoriaId);
                if (criado.getTipo() == TipoInventario.PONTUAL) {
                    redirect.addFlashAttribute("sucesso", "Inventário criado. A contagem já pode começar.");
                    return "redirect:/inventarios/" + criado.getId();
                }
                redirect.addFlashAttribute("sucesso", "Inventário periódico agendado.");
                return "redirect:/inventarios";
            } catch (IllegalArgumentException e) {
                result.reject("inventario.invalido", e.getMessage());
            }
        }
        model.addAttribute("titulo", "Novo inventário");
        model.addAttribute("setorId", setorId);
        model.addAttribute("categoriaId", categoriaId);
        carregarOpcoes(model);
        return "inventarios/formulario";
    }

    // Tela do inventário: o conteúdo muda conforme o status (agendado, em contagem, fechado, cancelado)
    @GetMapping("/{id}")
    public String detalhe(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        return repository.findById(id).map(inventario -> {
            List<ItemInventario> itens = itemRepository.listarPorInventario(id);
            model.addAttribute("inventario", inventario);
            model.addAttribute("itens", itens);
            model.addAttribute("contados", itens.stream().filter(i -> i.getQuantidadeContada() != null).count());
            model.addAttribute("vencido", service.estaVencido(inventario));
            return "inventarios/contagem";
        }).orElseGet(() -> {
            redirect.addFlashAttribute("erro", "Inventário não encontrado.");
            return "redirect:/inventarios";
        });
    }

    @PostMapping("/{id}/iniciar")
    public String iniciar(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            service.iniciar(id);
            redirect.addFlashAttribute("sucesso", "Contagem iniciada. Digite a quantidade real de cada item.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/inventarios/" + id;
    }

    // Recebe os campos "contagem_<id do item>" da tela; campo vazio = item ainda não contado
    @PostMapping("/{id}/contagem")
    public String salvarContagem(@PathVariable Long id, @RequestParam Map<String, String> parametros,
                                 RedirectAttributes redirect) {
        try {
            Map<Long, Integer> contagens = new HashMap<>();
            for (Map.Entry<String, String> parametro : parametros.entrySet()) {
                if (!parametro.getKey().startsWith("contagem_")) continue;
                contagens.put(lerItemId(parametro.getKey()), lerQuantidade(parametro.getValue()));
            }
            service.registrarContagens(id, contagens);
            redirect.addFlashAttribute("sucesso", "Contagem salva.");
            if ("divergencias".equals(parametros.get("ir"))) {
                return "redirect:/inventarios/" + id + "/divergencias";
            }
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/inventarios/" + id;
    }

    @GetMapping("/{id}/divergencias")
    public String divergencias(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        return repository.findById(id).map(inventario -> {
            if (inventario.getStatus() != StatusInventario.EM_CONTAGEM) {
                return "redirect:/inventarios/" + id;   // divergências só fazem sentido durante a contagem
            }
            model.addAttribute("inventario", inventario);
            model.addAttribute("resumo", service.divergencias(id));
            return "inventarios/divergencias";
        }).orElseGet(() -> {
            redirect.addFlashAttribute("erro", "Inventário não encontrado.");
            return "redirect:/inventarios";
        });
    }

    @PostMapping("/{id}/fechar")
    public String fechar(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            service.fechar(id);
            redirect.addFlashAttribute("sucesso", "Inventário fechado. Os ajustes foram aplicados ao estoque.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/inventarios/" + id;
    }

    @PostMapping("/{id}/cancelar")
    public String cancelar(@PathVariable Long id, RedirectAttributes redirect) {
        try {
            service.cancelar(id);
            redirect.addFlashAttribute("sucesso", "Inventário cancelado.");
        } catch (IllegalArgumentException e) {
            redirect.addFlashAttribute("erro", e.getMessage());
        }
        return "redirect:/inventarios/" + id;
    }

    // Listas dos <select> do formulário
    private void carregarOpcoes(Model model) {
        model.addAttribute("tipos", TipoInventario.values());
        model.addAttribute("periodicidades", PeriodicidadeInventario.values());
        model.addAttribute("escopos", EscopoInventario.values());
        model.addAttribute("setores", setorRepository.findAllByOrderByNomeAsc());
        model.addAttribute("categorias", categoriaRepository.findAllByOrderByNomeAsc());
    }

    private Long lerItemId(String chave) {
        try {
            return Long.valueOf(chave.substring("contagem_".length()));
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("Dados da contagem inválidos. Recarregue a página e tente de novo.");
        }
    }

    // Vazio = não contado. Texto ou decimal vira mensagem de erro (nunca erro 500).
    private Integer lerQuantidade(String texto) {
        if (texto == null || texto.isBlank()) return null;
        try {
            return Integer.valueOf(texto.trim());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("A quantidade contada deve ser um número inteiro de 0 a 100.000.000.");
        }
    }
}
