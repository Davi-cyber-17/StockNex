package br.com.stocknex.componentes.service;

import br.com.stocknex.componentes.model.Componente;
import br.com.stocknex.componentes.model.OrigemMovimentacao;
import br.com.stocknex.componentes.repository.ComponenteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Leitor de código (câmera do celular): identifica o componente pelo texto lido e registra entradas e saídas.
// Toda alteração de estoque passa pelo MovimentacaoService (origem LEITOR_CODIGO).
@Service
public class LeitorService {
    public static final int QUANTIDADE_MAXIMA = 1_000_000;
    private static final long ESTOQUE_MAXIMO_POSSIVEL = 2_000_000_000L;
    private static final String OBSERVACAO = "Leitor de código (celular)";

    // O QR das etiquetas traz um endereço terminado em /componentes/{id}
    private static final Pattern ENDERECO_DO_ITEM = Pattern.compile("/componentes/(\\d+)(?:[/?#].*)?$");

    // O que a tela do leitor mostra do componente encontrado
    public record ComponenteLeitor(Long id, String codigo, String nome, String localizacao, int quantidade,
                                   int minimo, int maximo, String situacao) {}

    // Resposta de uma entrada ou saída (quantidadeAtual é nula quando deu erro antes de saber o saldo)
    public record Resultado(boolean sucesso, String mensagem, Integer quantidadeAtual) {}

    private final ComponenteRepository componenteRepository;
    private final MovimentacaoService movimentacaoService;

    public LeitorService(ComponenteRepository componenteRepository, MovimentacaoService movimentacaoService) {
        this.componenteRepository = componenteRepository;
        this.movimentacaoService = movimentacaoService;
    }

    // O texto lido pode ser o endereço do QR (/componentes/12) ou o código do componente (código de barras)
    @Transactional(readOnly = true)
    public Optional<ComponenteLeitor> buscar(String texto) {
        if (texto == null || texto.isBlank()) return Optional.empty();
        String lido = texto.trim();

        Optional<Componente> componente;
        Matcher endereco = ENDERECO_DO_ITEM.matcher(lido);
        if (endereco.find()) {
            try {
                componente = componenteRepository.findById(Long.valueOf(endereco.group(1)));
            } catch (NumberFormatException e) {
                componente = Optional.empty();   // número grande demais para ser um id
            }
        } else {
            componente = componenteRepository.findByCodigoIgnoreCase(lido);
        }
        return componente.map(this::paraLeitor);
    }

    // tipo: "ENTRADA" ou "SAIDA"
    @Transactional
    public Resultado movimentar(Long id, String tipo, int quantidade) {
        if (quantidade < 1 || quantidade > QUANTIDADE_MAXIMA) {
            throw new IllegalArgumentException("Informe uma quantidade inteira de 1 a 1.000.000.");
        }
        boolean entrada = "ENTRADA".equals(tipo);
        if (!entrada && !"SAIDA".equals(tipo)) {
            throw new IllegalArgumentException("Escolha entrada ou saída.");
        }
        if (id == null) throw new IllegalArgumentException("Componente não encontrado.");

        // Relê o componente travando a linha: duas leituras ao mesmo tempo não usam o mesmo saldo
        List<Componente> encontrados = componenteRepository.buscarComBloqueio(List.of(id));
        if (encontrados.isEmpty()) throw new IllegalArgumentException("Componente não encontrado.");
        Componente componente = encontrados.get(0);

        if (entrada) {
            long novoSaldo = (long) estoqueDe(componente) + quantidade;
            if (novoSaldo > ESTOQUE_MAXIMO_POSSIVEL) {
                throw new IllegalArgumentException("O estoque ficaria alto demais com essa entrada.");
            }
            movimentacaoService.entrada(componente, quantidade, OrigemMovimentacao.LEITOR_CODIGO, OBSERVACAO);
        } else {
            // saída acima do estoque é recusada pelo MovimentacaoService, sem alterar nada
            movimentacaoService.saida(componente, quantidade, OrigemMovimentacao.LEITOR_CODIGO, OBSERVACAO);
        }

        int atual = estoqueDe(componente);
        return new Resultado(true, (entrada ? "Entrada" : "Saída") + " de " + quantidade + " unidade(s) de "
                + componente.getCodigo() + " registrada. Estoque atual: " + atual + ".", atual);
    }

    private ComponenteLeitor paraLeitor(Componente c) {
        return new ComponenteLeitor(c.getId(), c.getCodigo(), c.getNome(), c.getLocalizacao(), estoqueDe(c),
                c.getEstoqueMinimo() == null ? 0 : c.getEstoqueMinimo(),
                c.getEstoqueMaximo() == null ? 0 : c.getEstoqueMaximo(), c.getStatusEstoque());
    }

    private int estoqueDe(Componente c) {
        return c.getQuantidade() == null ? 0 : c.getQuantidade();
    }
}