package br.com.stocknex.componentes.service;

import br.com.stocknex.componentes.model.*;
import br.com.stocknex.componentes.repository.*;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Regras do inventário (contagem física), pontual e periódico.
// Todo o fluxo é @Transactional: ou grava tudo, ou não grava nada.
@Service
public class InventarioService {
    private static final int CONTAGEM_MAXIMA = 100_000_000;

    // Um item contado cujo valor difere do estoque atual do sistema
    public record Divergencia(ItemInventario item, int estoqueAtual, int contada, int diferenca, boolean estoqueMudou) {}

    // Resumo da tela de divergências
    public record ResumoDivergencias(List<Divergencia> divergentes, List<ItemInventario> naoContados, int semDivergencia) {}

    private final InventarioRepository repository;
    private final ItemInventarioRepository itemRepository;
    private final ComponenteRepository componenteRepository;
    private final SetorRepository setorRepository;
    private final CategoriaRepository categoriaRepository;
    private final MovimentacaoService movimentacaoService;
    private final Clock relogio;

    public InventarioService(InventarioRepository repository, ItemInventarioRepository itemRepository,
                             ComponenteRepository componenteRepository, SetorRepository setorRepository,
                             CategoriaRepository categoriaRepository, MovimentacaoService movimentacaoService,
                             Clock relogio) {
        this.repository = repository;
        this.itemRepository = itemRepository;
        this.componenteRepository = componenteRepository;
        this.setorRepository = setorRepository;
        this.categoriaRepository = categoriaRepository;
        this.movimentacaoService = movimentacaoService;
        this.relogio = relogio;
    }

    // ---------- criar ----------

    // Cria o inventário. O pontual já começa a contagem; o periódico fica AGENDADO até alguém iniciar.
    @Transactional
    public Inventario criar(Inventario form, Long setorId, Long categoriaId) {
        form.setId(null);
        if (form.getTipo() == TipoInventario.PERIODICO) {
            if (form.getPeriodicidade() == null) {
                throw new IllegalArgumentException("Escolha a periodicidade do inventário periódico.");
            }
            if (form.getDataPrevista() == null) {
                throw new IllegalArgumentException("Informe a data prevista do primeiro inventário.");
            }
        } else {
            form.setPeriodicidade(null);
            form.setDataPrevista(hoje());
        }
        definirEscopo(form, setorId, categoriaId);

        form.setNome(form.getNome().trim());
        form.setStatus(StatusInventario.AGENDADO);
        form.setCriadoEm(agora());
        repository.save(form);

        if (form.getTipo() == TipoInventario.PONTUAL) {
            iniciarContagem(form);
        }
        return form;
    }

    private void definirEscopo(Inventario inv, Long setorId, Long categoriaId) {
        switch (inv.getEscopo()) {
            case SETOR -> {
                if (setorId == null) throw new IllegalArgumentException("Escolha o setor do inventário.");
                Setor setor = setorRepository.findById(setorId)
                        .orElseThrow(() -> new IllegalArgumentException("Setor não encontrado."));
                inv.setEscopoId(setor.getId());
                inv.setEscopoNome(setor.getNome());
            }
            case CATEGORIA -> {
                if (categoriaId == null) throw new IllegalArgumentException("Escolha a categoria do inventário.");
                Categoria categoria = categoriaRepository.findById(categoriaId)
                        .orElseThrow(() -> new IllegalArgumentException("Categoria não encontrada."));
                inv.setEscopoId(categoria.getId());
                inv.setEscopoNome(categoria.getNome());
            }
            default -> {
                inv.setEscopoId(null);
                inv.setEscopoNome(null);
            }
        }
    }

    // ---------- iniciar ----------

    @Transactional
    public void iniciar(Long inventarioId) {
        Inventario inv = buscarComBloqueio(inventarioId);
        if (inv.getStatus() != StatusInventario.AGENDADO) {
            throw new IllegalArgumentException("Só é possível iniciar a contagem de um inventário agendado.");
        }
        iniciarContagem(inv);
    }

    // Gera a lista dos itens a conferir (conforme o escopo) e passa para EM_CONTAGEM
    private void iniciarContagem(Inventario inv) {
        List<Componente> componentes = componentesDoEscopo(inv);
        if (componentes.isEmpty()) {
            throw new IllegalArgumentException("Nenhum componente encontrado para este escopo; não há o que contar.");
        }

        List<ItemInventario> itens = new ArrayList<>();
        for (Componente c : componentes) {
            ItemInventario item = new ItemInventario();
            item.setInventario(inv);
            item.setComponente(c);
            item.setQuantidadeInicial(c.getQuantidade() == null ? 0 : c.getQuantidade());
            itens.add(item);
        }
        itemRepository.saveAll(itens);

        inv.setStatus(StatusInventario.EM_CONTAGEM);
        inv.setIniciadoEm(agora());
        repository.save(inv);
    }

    private List<Componente> componentesDoEscopo(Inventario inv) {
        switch (inv.getEscopo()) {
            case SETOR:
                if (inv.getEscopoId() == null || !setorRepository.existsById(inv.getEscopoId())) {
                    throw new IllegalArgumentException("O setor deste inventário não existe mais.");
                }
                return componenteRepository.listarPorSetor(inv.getEscopoId());
            case CATEGORIA:
                if (inv.getEscopoId() == null || !categoriaRepository.existsById(inv.getEscopoId())) {
                    throw new IllegalArgumentException("A categoria deste inventário não existe mais.");
                }
                return componenteRepository.listarPorCategoria(inv.getEscopoId());
            default:
                return componenteRepository.findAll(Sort.by("codigo"));
        }
    }

    // ---------- contagem ----------

    // Grava as quantidades digitadas (itemId -> quantidade; valor nulo = limpar a contagem do item).
    // Valida tudo antes de gravar: se algum valor for inválido, nada é salvo.
    @Transactional
    public void registrarContagens(Long inventarioId, Map<Long, Integer> contagens) {
        Inventario inv = buscarComBloqueio(inventarioId);
        if (inv.getStatus() != StatusInventario.EM_CONTAGEM) {
            throw new IllegalArgumentException("Só é possível registrar a contagem de um inventário em contagem.");
        }

        Map<Long, ItemInventario> itens = new HashMap<>();
        for (ItemInventario item : itemRepository.listarPorInventario(inventarioId)) itens.put(item.getId(), item);

        for (Map.Entry<Long, Integer> contagem : contagens.entrySet()) {
            if (!itens.containsKey(contagem.getKey())) {
                throw new IllegalArgumentException("Um dos itens não pertence a este inventário.");
            }
            Integer valor = contagem.getValue();
            if (valor != null && (valor < 0 || valor > CONTAGEM_MAXIMA)) {
                throw new IllegalArgumentException(
                        "A quantidade contada deve ser um número inteiro de 0 a 100.000.000.");
            }
        }

        for (Map.Entry<Long, Integer> contagem : contagens.entrySet()) {
            ItemInventario item = itens.get(contagem.getKey());
            item.setQuantidadeContada(contagem.getValue());
            itemRepository.save(item);
        }
    }

    // ---------- divergências ----------

    @Transactional(readOnly = true)
    public ResumoDivergencias divergencias(Long inventarioId) {
        return montarDivergencias(itemRepository.listarPorInventario(inventarioId));
    }

    // Compara a contagem com o estoque ATUAL do componente (só faz contas com a lista recebida)
    public ResumoDivergencias montarDivergencias(List<ItemInventario> itens) {
        List<Divergencia> divergentes = new ArrayList<>();
        List<ItemInventario> naoContados = new ArrayList<>();
        int semDivergencia = 0;

        for (ItemInventario item : itens) {
            if (item.getQuantidadeContada() == null) {
                naoContados.add(item);
                continue;
            }
            int atual = estoqueDe(item.getComponente());
            int contada = item.getQuantidadeContada();
            if (contada == atual) {
                semDivergencia++;
            } else {
                boolean mudou = item.getQuantidadeInicial() != null && item.getQuantidadeInicial() != atual;
                divergentes.add(new Divergencia(item, atual, contada, contada - atual, mudou));
            }
        }
        return new ResumoDivergencias(divergentes, naoContados, semDivergencia);
    }

    // ---------- fechar ----------

    // Gera os ajustes AJUSTE_INVENTARIO e fecha o inventário. Só pode ser feito UMA vez.
    @Transactional
    public void fechar(Long inventarioId) {
        Inventario inv = buscarComBloqueio(inventarioId);   // trava a linha: impede fechar duas vezes ao mesmo tempo
        if (inv.getStatus() == StatusInventario.FECHADO) {
            throw new IllegalArgumentException("Este inventário já foi fechado.");
        }
        if (inv.getStatus() != StatusInventario.EM_CONTAGEM) {
            throw new IllegalArgumentException("Só é possível fechar um inventário em contagem.");
        }

        List<ItemInventario> itens = itemRepository.listarPorInventario(inventarioId);
        boolean algumContado = itens.stream().anyMatch(i -> i.getQuantidadeContada() != null);
        if (!algumContado) {
            throw new IllegalArgumentException("Registre a contagem de pelo menos um item antes de fechar.");
        }

        // Relê os componentes TRAVANDO as linhas: o ajuste parte do saldo de verdade
        List<Long> ids = new ArrayList<>();
        for (ItemInventario item : itens) ids.add(item.getComponente().getId());
        Map<Long, Componente> componentes = new HashMap<>();
        for (Componente c : componenteRepository.buscarComBloqueio(ids)) componentes.put(c.getId(), c);

        String observacao = "Inventário: " + inv.getNome();
        for (ItemInventario item : itens) {
            if (item.getQuantidadeContada() == null) continue;   // não contado: não ajusta
            Componente c = componentes.get(item.getComponente().getId());
            int saldoAntes = estoqueDe(c);
            // diferença zero não registra nada (regra do MovimentacaoService)
            movimentacaoService.ajustarPara(c, item.getQuantidadeContada(),
                    TipoMovimentacao.AJUSTE_INVENTARIO, OrigemMovimentacao.INVENTARIO, observacao);
            item.setAjusteAplicado(item.getQuantidadeContada() - saldoAntes);
            itemRepository.save(item);
        }

        inv.setStatus(StatusInventario.FECHADO);
        inv.setFechadoEm(agora());
        repository.save(inv);

        agendarProxima(inv);
    }

    // Inventário periódico fechado gera a próxima ocorrência (a partir da data do fechamento)
    private void agendarProxima(Inventario fechado) {
        if (!fechado.isPeriodico() || fechado.getPeriodicidade() == null) return;

        Inventario proximo = new Inventario();
        proximo.setNome(fechado.getNome());
        proximo.setTipo(fechado.getTipo());
        proximo.setPeriodicidade(fechado.getPeriodicidade());
        proximo.setEscopo(fechado.getEscopo());
        proximo.setEscopoId(fechado.getEscopoId());
        proximo.setEscopoNome(fechado.getEscopoNome());
        proximo.setDataPrevista(hoje().plusMonths(fechado.getPeriodicidade().getMeses()));
        proximo.setStatus(StatusInventario.AGENDADO);
        proximo.setCriadoEm(agora());
        repository.save(proximo);
    }

    // ---------- cancelar ----------

    // Cancela a ocorrência. Em inventário periódico, isso ENCERRA a série (não agenda a próxima).
    @Transactional
    public void cancelar(Long inventarioId) {
        Inventario inv = buscarComBloqueio(inventarioId);
        if (inv.getStatus() == StatusInventario.FECHADO) {
            throw new IllegalArgumentException("Um inventário fechado não pode ser cancelado.");
        }
        if (inv.getStatus() == StatusInventario.CANCELADO) {
            throw new IllegalArgumentException("Este inventário já foi cancelado.");
        }
        inv.setStatus(StatusInventario.CANCELADO);
        repository.save(inv);
    }

    // ---------- lembrete ----------

    // Vencido = ainda não encerrado e com data prevista de hoje ou anterior
    public boolean estaVencido(Inventario inv) {
        boolean aberto = inv.getStatus() == StatusInventario.AGENDADO || inv.getStatus() == StatusInventario.EM_CONTAGEM;
        return aberto && inv.getDataPrevista() != null && !inv.getDataPrevista().isAfter(hoje());
    }

    @Transactional(readOnly = true)
    public List<Inventario> vencidos() {
        return repository.listarVencidos(List.of(StatusInventario.AGENDADO, StatusInventario.EM_CONTAGEM), hoje());
    }

    // ---------- apoio ----------

    private Inventario buscarComBloqueio(Long id) {
        return repository.buscarComBloqueio(id)
                .orElseThrow(() -> new IllegalArgumentException("Inventário não encontrado."));
    }

    private int estoqueDe(Componente c) {
        return c == null || c.getQuantidade() == null ? 0 : c.getQuantidade();
    }

    private LocalDate hoje() {
        return LocalDate.now(relogio);
    }

    private LocalDateTime agora() {
        return LocalDateTime.now(relogio);
    }
}
