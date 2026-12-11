package br.com.stocknex.componentes.service;

import br.com.stocknex.componentes.model.Categoria;
import br.com.stocknex.componentes.model.Componente;
import br.com.stocknex.componentes.model.Gaveta;
import br.com.stocknex.componentes.model.StatusInventario;
import br.com.stocknex.componentes.repository.CategoriaRepository;
import br.com.stocknex.componentes.repository.ComponenteFornecedorRepository;
import br.com.stocknex.componentes.repository.ComponenteRepository;
import br.com.stocknex.componentes.repository.GavetaRepository;
import br.com.stocknex.componentes.repository.ItemBomRepository;
import br.com.stocknex.componentes.repository.ItemInventarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

// Ações em lote na lista de componentes: mudar categoria, mudar local e excluir.
// Cada componente é avaliado separadamente: os que não podem ser alterados ficam "bloqueados",
// com o motivo, e NUNCA impedem que os demais sejam processados.
@Service
public class AcaoLoteService {
    public static final int LIMITE_SELECAO = 500;
    private static final int TAMANHO_LOCALIZACAO = 150;

    // Um componente que não foi alterado, e por quê
    public record Bloqueado(String codigo, String nome, String motivo) {}

    // Resumo mostrado depois da ação
    public record Resultado(String acao, int alterados, List<Bloqueado> bloqueados) {}

    private final ComponenteRepository componenteRepository;
    private final CategoriaRepository categoriaRepository;
    private final GavetaRepository gavetaRepository;
    private final ComponenteFornecedorRepository vinculoRepository;
    private final ItemBomRepository bomRepository;
    private final ItemInventarioRepository inventarioItemRepository;

    public AcaoLoteService(ComponenteRepository componenteRepository, CategoriaRepository categoriaRepository,
                           GavetaRepository gavetaRepository, ComponenteFornecedorRepository vinculoRepository,
                           ItemBomRepository bomRepository, ItemInventarioRepository inventarioItemRepository) {
        this.componenteRepository = componenteRepository;
        this.categoriaRepository = categoriaRepository;
        this.gavetaRepository = gavetaRepository;
        this.vinculoRepository = vinculoRepository;
        this.bomRepository = bomRepository;
        this.inventarioItemRepository = inventarioItemRepository;
    }

    // ---------- seleção ----------

    // Confere o tamanho da seleção e tira ids repetidos (mantendo a ordem)
    public List<Long> validarSelecao(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            throw new IllegalArgumentException("Selecione pelo menos um componente.");
        }
        Set<Long> unicos = new LinkedHashSet<>(ids);
        unicos.remove(null);
        if (unicos.isEmpty()) {
            throw new IllegalArgumentException("Selecione pelo menos um componente.");
        }
        if (unicos.size() > LIMITE_SELECAO) {
            throw new IllegalArgumentException("Selecione no máximo " + LIMITE_SELECAO + " componentes por vez.");
        }
        return new ArrayList<>(unicos);
    }

    // Componentes selecionados que ainda existem, ordenados pelo código
    @Transactional(readOnly = true)
    public List<Componente> carregar(Collection<Long> ids) {
        List<Componente> componentes = new ArrayList<>(componenteRepository.findAllById(validarSelecao(ids)));
        componentes.sort(Comparator.comparing(Componente::getCodigo));
        return componentes;
    }

    // ---------- mudar categoria ----------

    // categoriaId nulo = tirar a categoria dos componentes
    @Transactional
    public Resultado mudarCategoria(Collection<Long> ids, Long categoriaId) {
        List<Long> selecionados = validarSelecao(ids);
        Categoria categoria = null;
        if (categoriaId != null) {
            categoria = categoriaRepository.findById(categoriaId)
                    .orElseThrow(() -> new IllegalArgumentException("Categoria não encontrada."));
        }

        List<Componente> encontrados = componenteRepository.findAllById(selecionados);
        for (Componente c : encontrados) c.setCategoria(categoria);
        componenteRepository.saveAll(encontrados);

        return new Resultado("Mudar categoria", encontrados.size(), naoEncontrados(selecionados, encontrados));
    }

    // ---------- mudar local ----------

    // Com gaveta: grava a gaveta e preenche a localização com o caminho dela.
    // Só com texto: grava o texto e remove a gaveta (o texto deixaria de combinar com ela).
    @Transactional
    public Resultado mudarLocal(Collection<Long> ids, Long gavetaId, String textoLocalizacao) {
        List<Long> selecionados = validarSelecao(ids);

        Gaveta gaveta = null;
        String localizacao;
        if (gavetaId != null) {
            gaveta = gavetaRepository.findById(gavetaId)
                    .orElseThrow(() -> new IllegalArgumentException("Gaveta não encontrada."));
            localizacao = gaveta.getCaminho();
        } else if (textoLocalizacao != null && !textoLocalizacao.isBlank()) {
            localizacao = textoLocalizacao.trim();
        } else {
            throw new IllegalArgumentException("Escolha uma gaveta ou informe o texto da localização.");
        }
        if (localizacao.length() > TAMANHO_LOCALIZACAO) {
            throw new IllegalArgumentException("A localização passa de " + TAMANHO_LOCALIZACAO
                    + " caracteres e não cabe no campo. Use um texto ou nomes de gaveta mais curtos.");
        }

        List<Componente> encontrados = componenteRepository.findAllById(selecionados);
        for (Componente c : encontrados) {
            c.setGaveta(gaveta);
            c.setLocalizacao(localizacao);
        }
        componenteRepository.saveAll(encontrados);

        return new Resultado("Mudar local", encontrados.size(), naoEncontrados(selecionados, encontrados));
    }

    // ---------- excluir ----------

    // Quais dos componentes NÃO podem ser excluídos (usado na prévia da confirmação e na execução).
    // São as mesmas três regras da exclusão individual: fornecedores, BOM e inventário em contagem.
    @Transactional(readOnly = true)
    public List<Bloqueado> bloqueiosDaExclusao(Collection<Long> ids) {
        List<Long> selecionados = validarSelecao(ids);
        List<Componente> encontrados = componenteRepository.findAllById(selecionados);
        return bloqueios(selecionados, encontrados);
    }

    @Transactional
    public Resultado excluir(Collection<Long> ids) {
        List<Long> selecionados = validarSelecao(ids);
        List<Componente> encontrados = componenteRepository.findAllById(selecionados);

        List<Bloqueado> bloqueados = bloqueios(selecionados, encontrados);
        Set<String> codigosBloqueados = new HashSet<>();
        for (Bloqueado b : bloqueados) codigosBloqueados.add(b.codigo());

        // O histórico de movimentações dos excluídos é apagado junto (já é assim na exclusão individual)
        List<Componente> livres = new ArrayList<>();
        for (Componente c : encontrados) {
            if (!codigosBloqueados.contains(c.getCodigo())) livres.add(c);
        }
        componenteRepository.deleteAll(livres);

        return new Resultado("Excluir", livres.size(), bloqueados);
    }

    // ---------- apoio ----------

    // Bloqueios por motivo (3 consultas agrupadas, sem uma consulta por componente) + ids que não existem mais
    private List<Bloqueado> bloqueios(List<Long> selecionados, List<Componente> encontrados) {
        List<Long> idsEncontrados = encontrados.stream().map(Componente::getId).toList();
        Set<Long> comFornecedor = new HashSet<>();
        Set<Long> naBom = new HashSet<>();
        Set<Long> emInventario = new HashSet<>();
        if (!idsEncontrados.isEmpty()) {   // evita consulta com lista vazia
            comFornecedor.addAll(vinculoRepository.idsComVinculo(idsEncontrados));
            naBom.addAll(bomRepository.idsComItens(idsEncontrados));
            emInventario.addAll(inventarioItemRepository.idsEmInventario(idsEncontrados, StatusInventario.EM_CONTAGEM));
        }

        List<Bloqueado> bloqueados = new ArrayList<>();
        List<Componente> ordenados = new ArrayList<>(encontrados);
        ordenados.sort(Comparator.comparing(Componente::getCodigo));
        for (Componente c : ordenados) {
            List<String> motivos = new ArrayList<>();
            if (comFornecedor.contains(c.getId())) {
                motivos.add("tem fornecedor(es) vinculado(s); remova os vínculos antes");
            }
            if (naBom.contains(c.getId())) {
                motivos.add("é usado na BOM de algum produto; remova-o das listas de materiais antes");
            }
            if (emInventario.contains(c.getId())) {
                motivos.add("está em um inventário em contagem; feche ou cancele o inventário antes");
            }
            if (!motivos.isEmpty()) {
                bloqueados.add(new Bloqueado(c.getCodigo(), c.getNome(), String.join("; ", motivos)));
            }
        }
        bloqueados.addAll(naoEncontrados(selecionados, encontrados));
        return bloqueados;
    }

    // Ids selecionados que não existem mais (por exemplo, excluídos por outra pessoa)
    private List<Bloqueado> naoEncontrados(List<Long> selecionados, List<Componente> encontrados) {
        Map<Long, Componente> porId = new HashMap<>();
        for (Componente c : encontrados) porId.put(c.getId(), c);

        List<Bloqueado> faltando = new ArrayList<>();
        for (Long id : selecionados) {
            if (!porId.containsKey(id)) {
                faltando.add(new Bloqueado("—", "Componente " + id, "não foi encontrado (talvez já tenha sido excluído)"));
            }
        }
        return faltando;
    }
}
