package br.com.stocknex.componentes.controller;

import br.com.stocknex.componentes.model.Componente;
import br.com.stocknex.componentes.model.StatusInventario;
import br.com.stocknex.componentes.model.OrigemMovimentacao;
import br.com.stocknex.componentes.repository.CategoriaRepository;
import br.com.stocknex.componentes.repository.ComponenteFornecedorRepository;
import br.com.stocknex.componentes.repository.ComponenteRepository;
import br.com.stocknex.componentes.repository.FornecedorRepository;
import br.com.stocknex.componentes.repository.GavetaRepository;
import br.com.stocknex.componentes.repository.ItemBomRepository;
import br.com.stocknex.componentes.repository.ItemInventarioRepository;
import br.com.stocknex.componentes.service.MovimentacaoService;
import jakarta.validation.Valid;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Controller;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

@Controller
@RequestMapping("/componentes")
public class ComponenteController {
    private final ComponenteRepository repository;
    private final MovimentacaoService movimentacaoService;
    private final CategoriaRepository categoriaRepository;
    private final GavetaRepository gavetaRepository;
    private final ComponenteFornecedorRepository vinculoRepository;
    private final FornecedorRepository fornecedorRepository;
    private final ItemBomRepository bomRepository;
    private final ItemInventarioRepository inventarioItemRepository;

    public ComponenteController(ComponenteRepository repository, MovimentacaoService movimentacaoService,
                                CategoriaRepository categoriaRepository, GavetaRepository gavetaRepository,
                                ComponenteFornecedorRepository vinculoRepository,
                                FornecedorRepository fornecedorRepository,
                                ItemBomRepository bomRepository,
                                ItemInventarioRepository inventarioItemRepository) {
        this.repository = repository;
        this.movimentacaoService = movimentacaoService;
        this.categoriaRepository = categoriaRepository;
        this.gavetaRepository = gavetaRepository;
        this.vinculoRepository = vinculoRepository;
        this.fornecedorRepository = fornecedorRepository;
        this.bomRepository = bomRepository;
        this.inventarioItemRepository = inventarioItemRepository;
    }

    // Dados do painel "Fornecedores" (só existe para componente já cadastrado)
    private void carregarFornecedores(Model model, Long componenteId) {
        if (componenteId == null) return;
        model.addAttribute("vinculos", vinculoRepository.listarPorComponente(componenteId));
        model.addAttribute("fornecedores", fornecedorRepository.findAllByOrderByNomeAsc());
    }

    // Opções dos <select> do formulário (categorias e gavetas)
    private void carregarOpcoes(Model model) {
        model.addAttribute("categorias", categoriaRepository.findAllByOrderByNomeAsc());
        model.addAttribute("gavetas", gavetaRepository.listarComCaminho());
    }

    @GetMapping
    public String listar(@RequestParam(required = false) String busca,
                         @RequestParam(required = false) Long categoriaId,
                         @RequestParam(defaultValue = "false") boolean agrupar,
                         Model model) {
        String texto = (busca != null && !busca.isBlank()) ? busca : "";
        // Sem busca e sem categoria, traz todos (igual ao comportamento anterior)
        List<Componente> componentes = repository.filtrar(texto, categoriaId == null ? 0L : categoriaId);
        model.addAttribute("componentes", componentes);
        model.addAttribute("busca", texto);
        model.addAttribute("categoriaId", categoriaId);
        model.addAttribute("agrupar", agrupar);
        model.addAttribute("categorias", categoriaRepository.findAllByOrderByNomeAsc());
        if (agrupar) model.addAttribute("grupos", agruparPorCategoria(componentes));
        model.addAttribute("total", repository.count());
        return "componentes/lista";
    }

    // Monta os grupos em ordem alfabética; "Sem categoria" fica por último
    private Map<String, List<Componente>> agruparPorCategoria(List<Componente> componentes) {
        Map<String, List<Componente>> porCategoria = new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
        List<Componente> semCategoria = new ArrayList<>();
        for (Componente c : componentes) {
            if (c.getCategoria() == null) semCategoria.add(c);
            else porCategoria.computeIfAbsent(c.getCategoria().getNome(), nome -> new ArrayList<>()).add(c);
        }
        Map<String, List<Componente>> grupos = new LinkedHashMap<>(porCategoria);
        if (!semCategoria.isEmpty()) grupos.computeIfAbsent("Sem categoria", nome -> new ArrayList<>()).addAll(semCategoria);
        return grupos;
    }

    @GetMapping("/novo")
    public String novo(Model model) {
        model.addAttribute("componente", new Componente());
        model.addAttribute("titulo", "Novo componente");
        carregarOpcoes(model);
        return "componentes/formulario";
    }

    @Transactional
    @PostMapping("/salvar")
    public String salvar(@Valid @ModelAttribute Componente componente, BindingResult result,
                         @RequestParam(required = false) Long categoriaId,
                         @RequestParam(required = false) Long gavetaId,
                         Model model, RedirectAttributes redirect) {
        // Categoria e gaveta são opcionais: vazio = sem categoria / sem gaveta
        componente.setCategoria(categoriaId == null ? null : categoriaRepository.findById(categoriaId).orElse(null));
        componente.setGaveta(gavetaId == null ? null : gavetaRepository.findById(gavetaId).orElse(null));

        if (componente.getEstoqueMinimo() != null && componente.getEstoqueMaximo() != null
                && componente.getEstoqueMinimo() > componente.getEstoqueMaximo()) {
            result.rejectValue("estoqueMinimo", "faixa.invalida", "O mínimo não pode ser maior que o máximo.");
        }
        boolean codigoDuplicado = componente.getId() == null
                ? repository.existsByCodigo(componente.getCodigo())
                : repository.existsByCodigoAndIdNot(componente.getCodigo(), componente.getId());
        if (codigoDuplicado) result.rejectValue("codigo", "codigo.duplicado", "Este código já está cadastrado.");

        if (result.hasErrors()) {
            model.addAttribute("titulo", componente.getId() == null ? "Novo componente" : "Editar componente");
            carregarOpcoes(model);
            carregarFornecedores(model, componente.getId());
            return "componentes/formulario";
        }

        // Histórico de estoque: guarda o que precisa ANTES do save(),
        // pois o save() pode alterar a instância (ex.: preencher o id)
        boolean ehNovo = componente.getId() == null;
        int quantidadeAnterior = 0;
        if (!ehNovo) {
            quantidadeAnterior = repository.findById(componente.getId())
                    .map(Componente::getQuantidade).orElse(0);
        }

        Componente salvo = repository.save(componente);

        if (ehNovo) {
            // Componente novo com saldo: registra a entrada "Saldo inicial"
            if (salvo.getQuantidade() > 0) {
                movimentacaoService.registrarSaldoInicial(salvo, OrigemMovimentacao.MANUAL);
            }
        } else if (salvo.getQuantidade() != quantidadeAnterior) {
            // Edição que mudou a quantidade: registra o ajuste manual
            movimentacaoService.registrarAjusteJaAplicado(salvo, quantidadeAnterior, OrigemMovimentacao.MANUAL);
        }

        redirect.addFlashAttribute("sucesso", "Componente salvo com sucesso!");
        return "redirect:/componentes";
    }

    @GetMapping("/editar/{id}")
    public String editar(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        return repository.findById(id).map(componente -> {
            model.addAttribute("componente", componente);
            model.addAttribute("titulo", "Editar componente");
            carregarOpcoes(model);
            carregarFornecedores(model, componente.getId());
            return "componentes/formulario";
        }).orElseGet(() -> {
            redirect.addFlashAttribute("erro", "Componente não encontrado.");
            return "redirect:/componentes";
        });
    }

    @PostMapping("/excluir/{id}")
    public String excluir(@PathVariable Long id, RedirectAttributes redirect) {
        if (repository.existsById(id)) {
            // Componente com fornecedores vinculados não é excluído (evita erro de chave estrangeira)
            long vinculos = vinculoRepository.countByComponenteId(id);
            if (vinculos > 0) {
                redirect.addFlashAttribute("erro", "Não é possível excluir: este componente tem " + vinculos
                        + " fornecedor(es) vinculado(s). Remova os vínculos antes.");
                return "redirect:/componentes";
            }
            // Componente usado na BOM de algum produto também não é excluído
            long produtos = bomRepository.countByComponenteId(id);
            if (produtos > 0) {
                redirect.addFlashAttribute("erro", "Não é possível excluir: este componente é usado na BOM de "
                        + produtos + " produto(s). Remova-o das listas de materiais antes.");
                return "redirect:/componentes";
            }
            // Componente em um inventário em contagem também não é excluído
            // (os itens de inventários já fechados ou cancelados são apagados junto, como o histórico)
            if (inventarioItemRepository.existsByComponenteIdAndInventarioStatus(id, StatusInventario.EM_CONTAGEM)) {
                redirect.addFlashAttribute("erro", "Não é possível excluir: este componente está em um inventário "
                        + "em contagem. Feche ou cancele o inventário antes.");
                return "redirect:/componentes";
            }
            repository.deleteById(id);
            redirect.addFlashAttribute("sucesso", "Componente excluído.");
        }
        return "redirect:/componentes";
    }
}