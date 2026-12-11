package br.com.stocknex.componentes.service;

import br.com.stocknex.componentes.model.Componente;
import br.com.stocknex.componentes.model.ItemBom;
import br.com.stocknex.componentes.model.OrigemMovimentacao;
import br.com.stocknex.componentes.model.Produto;
import br.com.stocknex.componentes.repository.ComponenteRepository;
import br.com.stocknex.componentes.repository.ItemBomRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Ação "montar N unidades": baixa do estoque todos os componentes da BOM em UMA transação.
// Ou baixa tudo, ou não baixa nada.
@Service
public class MontagemService {
    private final ItemBomRepository itemRepository;
    private final ComponenteRepository componenteRepository;
    private final MovimentacaoService movimentacaoService;

    public MontagemService(ItemBomRepository itemRepository, ComponenteRepository componenteRepository,
                           MovimentacaoService movimentacaoService) {
        this.itemRepository = itemRepository;
        this.componenteRepository = componenteRepository;
        this.movimentacaoService = movimentacaoService;
    }

    @Transactional
    public void montar(Produto produto, int unidades) {
        if (unidades < 1 || unidades > BomService.LIMITE_QUANTIDADE) {
            throw new IllegalArgumentException("Informe de 1 a 1.000.000 unidades para montar.");
        }

        List<ItemBom> itens = itemRepository.findByProdutoIdOrderById(produto.getId());
        if (itens.isEmpty()) {
            throw new IllegalArgumentException("Cadastre os itens da BOM antes de montar.");
        }

        // Relê os componentes TRAVANDO as linhas: o saldo usado nas contas é o saldo atual de verdade
        List<Long> ids = new ArrayList<>();
        for (ItemBom item : itens) ids.add(item.getComponente().getId());
        Map<Long, Componente> componentes = new HashMap<>();
        for (Componente c : componenteRepository.buscarComBloqueio(ids)) componentes.put(c.getId(), c);

        // 1) Confere TODOS os itens antes de baixar qualquer coisa (long evita estouro nas contas)
        List<String> faltas = new ArrayList<>();
        for (ItemBom item : itens) {
            Componente c = componentes.get(item.getComponente().getId());
            long necessario = (long) item.getQuantidade() * unidades;
            int disponivel = c.getQuantidade() == null ? 0 : c.getQuantidade();
            if (necessario > disponivel) {
                faltas.add(c.getNome() + " (precisa de " + necessario + ", há " + disponivel + ")");
            }
        }
        if (!faltas.isEmpty()) {
            throw new IllegalArgumentException("Estoque insuficiente para montar " + unidades
                    + " unidade(s). Faltam: " + String.join("; ", faltas) + ".");
        }

        // 2) Tudo certo: baixa cada item (cada baixa grava sua movimentação BAIXA_BOM)
        String observacao = "Montagem de " + unidades + " unidade(s) de " + produto.getNome();
        for (ItemBom item : itens) {
            Componente c = componentes.get(item.getComponente().getId());
            int quantidade = item.getQuantidade() * unidades;   // cabe em int: já é menor que o estoque
            movimentacaoService.baixaBom(c, quantidade, OrigemMovimentacao.BOM, observacao);
        }
    }
}
