package br.com.stocknex.componentes.service;

import br.com.stocknex.componentes.model.Componente;
import br.com.stocknex.componentes.model.ItemBom;
import br.com.stocknex.componentes.model.Produto;
import br.com.stocknex.componentes.repository.ComponenteRepository;
import br.com.stocknex.componentes.repository.ItemBomRepository;
import br.com.stocknex.componentes.repository.ProdutoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

// Regras da lista de materiais (BOM): cálculo de quantas unidades dá para montar e gestão dos itens.
@Service
public class BomService {
    public static final int LIMITE_QUANTIDADE = 1_000_000;

    // Um item com as contas feitas: quantas unidades ELE permite montar e se é o limitante
    public record ItemCalculo(ItemBom item, int estoque, int possiveis, boolean limitante) {}

    // Resultado do cálculo: itens, unidades que dá para montar e o componente limitante (nulo se não há itens)
    public record Calculo(List<ItemCalculo> itens, int unidadesPossiveis, Componente limitante) {
        public boolean temItens() {
            return !itens.isEmpty();
        }
    }

    private final ProdutoRepository produtoRepository;
    private final ComponenteRepository componenteRepository;
    private final ItemBomRepository itemRepository;

    public BomService(ProdutoRepository produtoRepository, ComponenteRepository componenteRepository,
                      ItemBomRepository itemRepository) {
        this.produtoRepository = produtoRepository;
        this.componenteRepository = componenteRepository;
        this.itemRepository = itemRepository;
    }

    @Transactional(readOnly = true)
    public Calculo calcularDoProduto(Long produtoId) {
        return calcular(itemRepository.listarPorProduto(produtoId));
    }

    // Para cada item: unidades possíveis = estoque ÷ quantidade por unidade (divisão inteira).
    // O total que dá para montar é o MENOR valor; o item que o causa é o limitante
    // (em caso de empate, vale o primeiro da lista, que vem ordenada pelo código).
    public Calculo calcular(List<ItemBom> itens) {
        int menor = 0;
        ItemBom limitante = null;
        List<Integer> possiveis = new ArrayList<>();

        for (ItemBom item : itens) {
            int estoque = estoqueDe(item.getComponente());
            int porUnidade = item.getQuantidade() == null ? 0 : item.getQuantidade();
            int quantas = porUnidade > 0 ? estoque / porUnidade : 0;
            possiveis.add(quantas);
            if (limitante == null || quantas < menor) {
                menor = quantas;
                limitante = item;
            }
        }

        List<ItemCalculo> calculados = new ArrayList<>();
        for (int i = 0; i < itens.size(); i++) {
            ItemBom item = itens.get(i);
            calculados.add(new ItemCalculo(item, estoqueDe(item.getComponente()), possiveis.get(i), item == limitante));
        }
        return new Calculo(calculados, menor, limitante == null ? null : limitante.getComponente());
    }

    @Transactional
    public void adicionarItem(Long produtoId, Long componenteId, Integer quantidade) {
        validarQuantidade(quantidade);
        Produto produto = produtoRepository.findById(produtoId)
                .orElseThrow(() -> new IllegalArgumentException("Produto não encontrado."));
        Componente componente = componenteRepository.findById(componenteId)
                .orElseThrow(() -> new IllegalArgumentException("Componente não encontrado."));
        if (itemRepository.existsByProdutoIdAndComponenteId(produtoId, componenteId)) {
            throw new IllegalArgumentException("Este componente já está na BOM deste produto.");
        }

        ItemBom item = new ItemBom();
        item.setProduto(produto);
        item.setComponente(componente);
        item.setQuantidade(quantidade);
        itemRepository.save(item);
    }

    @Transactional
    public void atualizarItem(Long produtoId, Long itemId, Integer quantidade) {
        validarQuantidade(quantidade);
        ItemBom item = buscar(produtoId, itemId);
        item.setQuantidade(quantidade);
        itemRepository.save(item);
    }

    @Transactional
    public void removerItem(Long produtoId, Long itemId) {
        itemRepository.delete(buscar(produtoId, itemId));
    }

    // Só encontra o item se ele for mesmo deste produto
    private ItemBom buscar(Long produtoId, Long itemId) {
        return itemRepository.findById(itemId)
                .filter(i -> Objects.equals(i.getProduto().getId(), produtoId))
                .orElseThrow(() -> new IllegalArgumentException("Item da BOM não encontrado."));
    }

    private void validarQuantidade(Integer quantidade) {
        if (quantidade == null || quantidade < 1) {
            throw new IllegalArgumentException("A quantidade por unidade deve ser maior que zero.");
        }
        if (quantidade > LIMITE_QUANTIDADE) {
            throw new IllegalArgumentException("A quantidade por unidade é alta demais (máximo 1.000.000).");
        }
    }

    private int estoqueDe(Componente c) {
        return c == null || c.getQuantidade() == null ? 0 : c.getQuantidade();
    }
}
