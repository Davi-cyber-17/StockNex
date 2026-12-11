package br.com.stocknex.componentes.service;

import br.com.stocknex.componentes.model.Componente;
import br.com.stocknex.componentes.model.ComponenteFornecedor;
import br.com.stocknex.componentes.repository.ComponenteFornecedorRepository;
import br.com.stocknex.componentes.repository.ComponenteRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

// Calcula o valor do estoque (quantidade x preço unitário).
// Qual preço vale para cada item:
//   1) o preço unitário do próprio componente;
//   2) senão, o preço do fornecedor PREFERENCIAL (se tiver preço);
//   3) senão, o item fica "sem preço" (nunca é contado como zero).
@Service
public class ValorEstoqueService {
    private static final Locale PT_BR = Locale.of("pt", "BR");

    // Um item da tabela. precoUnitario e valor são nulos quando o item está sem preço.
    public record ItemValor(Componente componente, BigDecimal precoUnitario, String origem, BigDecimal valor) {
        public boolean temPreco() {
            return precoUnitario != null;
        }

        public String precoFormatado() {
            return precoUnitario == null ? "sem preço" : formatarPreco(precoUnitario);
        }

        public String valorFormatado() {
            return valor == null ? "sem preço" : formatarMoeda(valor);
        }
    }

    // O resumo da tela: itens, total e as contagens de itens com e sem preço
    public record Resumo(List<ItemValor> itens, BigDecimal valorTotal, int itensComPreco, int itensSemPreco) {
        public String valorTotalFormatado() {
            return formatarMoeda(valorTotal);
        }
    }

    private final ComponenteRepository componenteRepository;
    private final ComponenteFornecedorRepository vinculoRepository;

    public ValorEstoqueService(ComponenteRepository componenteRepository,
                               ComponenteFornecedorRepository vinculoRepository) {
        this.componenteRepository = componenteRepository;
        this.vinculoRepository = vinculoRepository;
    }

    // Duas consultas: todos os componentes e todos os vínculos preferenciais (sem N+1)
    @Transactional(readOnly = true)
    public Resumo calcular() {
        return montarResumo(componenteRepository.findAll(Sort.by("codigo")),
                vinculoRepository.listarPreferenciais());
    }

    // Só faz as contas com listas já carregadas (por isso é fácil de testar, sem banco)
    public Resumo montarResumo(List<Componente> componentes, List<ComponenteFornecedor> preferenciais) {
        Map<Long, ComponenteFornecedor> preferencialPorComponente = new HashMap<>();
        for (ComponenteFornecedor v : preferenciais) {
            preferencialPorComponente.put(v.getComponente().getId(), v);
        }

        List<ItemValor> itens = new ArrayList<>();
        BigDecimal total = BigDecimal.ZERO;
        int comPreco = 0;
        int semPreco = 0;

        for (Componente c : componentes) {
            BigDecimal preco = null;
            String origem = null;

            if (c.getPrecoUnitario() != null) {
                preco = c.getPrecoUnitario();
                origem = "Informado no componente";
            } else {
                ComponenteFornecedor v = preferencialPorComponente.get(c.getId());
                if (v != null && v.getPreco() != null) {
                    preco = v.getPreco();
                    origem = "Fornecedor preferencial: " + v.getFornecedor().getNome();
                }
            }

            if (preco == null) {
                itens.add(new ItemValor(c, null, null, null));
                semPreco++;
            } else {
                int quantidade = c.getQuantidade() == null ? 0 : c.getQuantidade();
                // O valor do item é arredondado em centavos; o total soma os valores já arredondados
                BigDecimal valor = preco.multiply(BigDecimal.valueOf(quantidade)).setScale(2, RoundingMode.HALF_UP);
                itens.add(new ItemValor(c, preco, origem, valor));
                total = total.add(valor);
                comPreco++;
            }
        }
        return new Resumo(itens, total, comPreco, semPreco);
    }

    // R$ 1.234,56
    static String formatarMoeda(BigDecimal valor) {
        return NumberFormat.getCurrencyInstance(PT_BR).format(valor);
    }

    // Preço unitário: de 2 a 4 casas decimais (ex.: R$ 0,0125)
    static String formatarPreco(BigDecimal preco) {
        NumberFormat formato = NumberFormat.getNumberInstance(PT_BR);
        formato.setMinimumFractionDigits(2);
        formato.setMaximumFractionDigits(4);
        return "R$ " + formato.format(preco);
    }
}
