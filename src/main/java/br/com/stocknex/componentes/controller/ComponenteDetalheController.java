package br.com.stocknex.componentes.controller;

import br.com.stocknex.componentes.model.Componente;
import br.com.stocknex.componentes.model.Movimentacao;
import br.com.stocknex.componentes.relatorio.Formatos;
import br.com.stocknex.componentes.relatorio.RelatorioService;
import br.com.stocknex.componentes.repository.ComponenteFornecedorRepository;
import br.com.stocknex.componentes.repository.ComponenteRepository;
import br.com.stocknex.componentes.repository.MovimentacaoRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import java.util.ArrayList;
import java.util.List;

// Tela de detalhe de um componente (é o que o QR code das etiquetas abre).
// Rota nova: /componentes/{id}. As rotas antigas (/novo, /editar/{id}...) continuam como estavam.
@Controller
public class ComponenteDetalheController {
    private static final int ULTIMAS_MOVIMENTACOES = 10;

    // Uma linha da lista de movimentações, já com os textos prontos para a tela
    public record Movimento(String dataHora, String tipo, String origem, int quantidade, Integer saldoAnterior,
                            Integer saldoApos, String observacao) {}

    private final ComponenteRepository repository;
    private final MovimentacaoRepository movimentacaoRepository;
    private final ComponenteFornecedorRepository vinculoRepository;

    public ComponenteDetalheController(ComponenteRepository repository, MovimentacaoRepository movimentacaoRepository,
                                       ComponenteFornecedorRepository vinculoRepository) {
        this.repository = repository;
        this.movimentacaoRepository = movimentacaoRepository;
        this.vinculoRepository = vinculoRepository;
    }

    // O {id:\\d+} garante que só números chegam aqui (/componentes/novo continua sendo a tela de cadastro)
    @GetMapping("/componentes/{id:\\d+}")
    public String detalhe(@PathVariable Long id, Model model, RedirectAttributes redirect) {
        return repository.findById(id).map(componente -> {
            model.addAttribute("componente", componente);
            model.addAttribute("preco", componente.getPrecoUnitario() == null
                    ? "sem preço" : Formatos.moeda(componente.getPrecoUnitario()));
            model.addAttribute("vinculos", vinculoRepository.listarPorComponente(id));
            model.addAttribute("movimentos", ultimasMovimentacoes(id));
            return "componentes/detalhe";
        }).orElseGet(() -> {
            redirect.addFlashAttribute("erro", "Componente não encontrado.");
            return "redirect:/componentes";
        });
    }

    private List<Movimento> ultimasMovimentacoes(Long id) {
        List<Movimento> movimentos = new ArrayList<>();
        for (Movimentacao m : movimentacaoRepository.listarUltimas(id, PageRequest.of(0, ULTIMAS_MOVIMENTACOES))) {
            movimentos.add(new Movimento(Formatos.dataHora(m.getDataHora()), RelatorioService.rotuloTipo(m.getTipo()),
                    RelatorioService.rotuloOrigem(m.getOrigem()), m.getQuantidade(), m.getSaldoAnterior(),
                    m.getSaldoApos(), m.getObservacao()));
        }
        return movimentos;
    }
}