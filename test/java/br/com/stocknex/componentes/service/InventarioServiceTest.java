package br.com.stocknex.componentes.service;

import br.com.stocknex.componentes.model.*;
import br.com.stocknex.componentes.repository.*;
import br.com.stocknex.componentes.service.InventarioService.ResumoDivergencias;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

// Testa o fluxo do inventário (sem banco de dados). O MovimentacaoService é o de verdade;
// só os repositórios são simulados. A data de "hoje" é fixa: 15/03/2026.
@ExtendWith(MockitoExtension.class)
class InventarioServiceTest {

    @Mock private InventarioRepository repository;
    @Mock private ItemInventarioRepository itemRepository;
    @Mock private ComponenteRepository componenteRepository;
    @Mock private SetorRepository setorRepository;
    @Mock private CategoriaRepository categoriaRepository;
    @Mock private MovimentacaoRepository movimentacaoRepository;

    private InventarioService service;
    private Clock relogio;
    private Componente resistor;
    private Componente capacitor;

    @BeforeEach
    void preparar() {
        relogio = Clock.fixed(Instant.parse("2026-03-15T12:00:00Z"), ZoneId.of("UTC"));
        MovimentacaoService movimentacaoService = new MovimentacaoService(movimentacaoRepository, componenteRepository);
        service = new InventarioService(repository, itemRepository, componenteRepository, setorRepository,
                categoriaRepository, movimentacaoService, relogio);
        resistor = componente(10L, "Resistor 10K", 100);
        capacitor = componente(11L, "Capacitor 100nF", 50);
    }

    private Componente componente(Long id, String nome, int quantidade) {
        Componente c = new Componente();
        c.setId(id);
        c.setCodigo("C" + id);
        c.setNome(nome);
        c.setQuantidade(quantidade);
        return c;
    }

    private Inventario inventario(TipoInventario tipo, PeriodicidadeInventario periodicidade, StatusInventario status) {
        Inventario inv = new Inventario();
        inv.setId(1L);
        inv.setNome("Contagem geral");
        inv.setTipo(tipo);
        inv.setPeriodicidade(periodicidade);
        inv.setEscopo(EscopoInventario.TODOS);
        inv.setDataPrevista(LocalDate.of(2026, 3, 1));
        inv.setStatus(status);
        return inv;
    }

    private ItemInventario item(Inventario inv, Componente c, Integer contada) {
        ItemInventario i = new ItemInventario();
        i.setInventario(inv);
        i.setComponente(c);
        i.setQuantidadeInicial(c.getQuantidade());
        i.setQuantidadeContada(contada);
        return i;
    }

    private void prepararFechamento(Inventario inv, List<ItemInventario> itens) {
        when(repository.buscarComBloqueio(1L)).thenReturn(Optional.of(inv));
        when(itemRepository.listarPorInventario(1L)).thenReturn(itens);
        when(componenteRepository.buscarComBloqueio(any())).thenReturn(List.of(resistor, capacitor));
    }

    // ---------- fechamento ----------

    @Test
    void fecharGeraAjustesDeInventarioComSaldosCorretos() {
        Inventario inv = inventario(TipoInventario.PONTUAL, null, StatusInventario.EM_CONTAGEM);
        ItemInventario a = item(inv, resistor, 90);     // falta 10
        ItemInventario b = item(inv, capacitor, 55);    // sobra 5
        prepararFechamento(inv, List.of(a, b));

        service.fechar(1L);

        assertEquals(90, resistor.getQuantidade());
        assertEquals(55, capacitor.getQuantidade());
        assertEquals(-10, a.getAjusteAplicado());
        assertEquals(5, b.getAjusteAplicado());

        ArgumentCaptor<Movimentacao> captor = ArgumentCaptor.forClass(Movimentacao.class);
        verify(movimentacaoRepository, times(2)).save(captor.capture());
        Movimentacao primeira = captor.getAllValues().get(0);
        assertEquals(TipoMovimentacao.AJUSTE_INVENTARIO, primeira.getTipo());
        assertEquals(OrigemMovimentacao.INVENTARIO, primeira.getOrigem());
        assertEquals(100, primeira.getSaldoAnterior());
        assertEquals(90, primeira.getSaldoApos());
        assertEquals("Inventário: Contagem geral", primeira.getObservacao());
        assertEquals(StatusInventario.FECHADO, inv.getStatus());
        assertNotNull(inv.getFechadoEm());
    }

    @Test
    void diferencaZeroNaoRegistraMovimentacao() {
        Inventario inv = inventario(TipoInventario.PONTUAL, null, StatusInventario.EM_CONTAGEM);
        ItemInventario igual = item(inv, resistor, 100);
        ItemInventario diferente = item(inv, capacitor, 49);
        prepararFechamento(inv, List.of(igual, diferente));

        service.fechar(1L);

        assertEquals(0, igual.getAjusteAplicado());
        verify(movimentacaoRepository, times(1)).save(any());
    }

    @Test
    void itensNaoContadosNaoSaoAjustados() {
        Inventario inv = inventario(TipoInventario.PONTUAL, null, StatusInventario.EM_CONTAGEM);
        ItemInventario contado = item(inv, resistor, 80);
        ItemInventario naoContado = item(inv, capacitor, null);
        prepararFechamento(inv, List.of(contado, naoContado));

        service.fechar(1L);

        assertEquals(50, capacitor.getQuantidade());
        assertNull(naoContado.getAjusteAplicado());
        verify(movimentacaoRepository, times(1)).save(any());
    }

    @Test
    void fecharDuasVezesERecusado() {
        Inventario inv = inventario(TipoInventario.PONTUAL, null, StatusInventario.FECHADO);
        when(repository.buscarComBloqueio(1L)).thenReturn(Optional.of(inv));

        IllegalArgumentException erro = assertThrows(IllegalArgumentException.class, () -> service.fechar(1L));

        assertEquals("Este inventário já foi fechado.", erro.getMessage());
        verify(movimentacaoRepository, never()).save(any());
        verify(repository, never()).save(any());
    }

    @Test
    void naoFechaSemNenhumItemContado() {
        Inventario inv = inventario(TipoInventario.PONTUAL, null, StatusInventario.EM_CONTAGEM);
        when(repository.buscarComBloqueio(1L)).thenReturn(Optional.of(inv));
        when(itemRepository.listarPorInventario(1L)).thenReturn(List.of(item(inv, resistor, null)));

        assertThrows(IllegalArgumentException.class, () -> service.fechar(1L));
        assertEquals(StatusInventario.EM_CONTAGEM, inv.getStatus());
    }

    // ---------- periódico ----------

    @Test
    void periodicoMensalGeraProximaOcorrenciaUmaMesDepois() {
        Inventario inv = inventario(TipoInventario.PERIODICO, PeriodicidadeInventario.MENSAL, StatusInventario.EM_CONTAGEM);
        prepararFechamento(inv, List.of(item(inv, resistor, 90)));

        service.fechar(1L);

        Inventario proximo = proximaOcorrencia();
        assertEquals(LocalDate.of(2026, 4, 15), proximo.getDataPrevista());
        assertEquals(StatusInventario.AGENDADO, proximo.getStatus());
        assertEquals(PeriodicidadeInventario.MENSAL, proximo.getPeriodicidade());
    }

    @Test
    void periodicoTrimestralGeraProximaOcorrenciaTresMesesDepois() {
        Inventario inv = inventario(TipoInventario.PERIODICO, PeriodicidadeInventario.TRIMESTRAL, StatusInventario.EM_CONTAGEM);
        prepararFechamento(inv, List.of(item(inv, resistor, 90)));

        service.fechar(1L);

        assertEquals(LocalDate.of(2026, 6, 15), proximaOcorrencia().getDataPrevista());
    }

    @Test
    void pontualNaoGeraProximaOcorrencia() {
        Inventario inv = inventario(TipoInventario.PONTUAL, null, StatusInventario.EM_CONTAGEM);
        prepararFechamento(inv, List.of(item(inv, resistor, 90)));

        service.fechar(1L);

        verify(repository, times(1)).save(any());   // só o próprio inventário sendo fechado
    }

    @Test
    void cancelarPeriodicoNaoAgendaAProxima() {
        Inventario inv = inventario(TipoInventario.PERIODICO, PeriodicidadeInventario.MENSAL, StatusInventario.AGENDADO);
        when(repository.buscarComBloqueio(1L)).thenReturn(Optional.of(inv));

        service.cancelar(1L);

        assertEquals(StatusInventario.CANCELADO, inv.getStatus());
        verify(repository, times(1)).save(inv);
    }

    private Inventario proximaOcorrencia() {
        ArgumentCaptor<Inventario> captor = ArgumentCaptor.forClass(Inventario.class);
        verify(repository, times(2)).save(captor.capture());
        return captor.getAllValues().stream()
                .filter(i -> i.getStatus() == StatusInventario.AGENDADO).findFirst().orElseThrow();
    }

    // ---------- vencido ----------

    @Test
    void vencidoSoSeNaoEncerradoEComDataDeHojeOuAnterior() {
        Inventario atrasado = inventario(TipoInventario.PERIODICO, PeriodicidadeInventario.MENSAL, StatusInventario.AGENDADO);
        atrasado.setDataPrevista(LocalDate.of(2026, 3, 14));
        Inventario venceHoje = inventario(TipoInventario.PERIODICO, PeriodicidadeInventario.MENSAL, StatusInventario.EM_CONTAGEM);
        venceHoje.setDataPrevista(LocalDate.of(2026, 3, 15));
        Inventario futuro = inventario(TipoInventario.PERIODICO, PeriodicidadeInventario.MENSAL, StatusInventario.AGENDADO);
        futuro.setDataPrevista(LocalDate.of(2026, 3, 16));
        Inventario fechado = inventario(TipoInventario.PERIODICO, PeriodicidadeInventario.MENSAL, StatusInventario.FECHADO);
        Inventario cancelado = inventario(TipoInventario.PERIODICO, PeriodicidadeInventario.MENSAL, StatusInventario.CANCELADO);

        assertTrue(service.estaVencido(atrasado));
        assertTrue(service.estaVencido(venceHoje));
        assertFalse(service.estaVencido(futuro));
        assertFalse(service.estaVencido(fechado));
        assertFalse(service.estaVencido(cancelado));
    }

    // ---------- iniciar / escopo ----------

    @Test
    void iniciarGeraItensDoEscopoPorCategoria() {
        Inventario inv = inventario(TipoInventario.PERIODICO, PeriodicidadeInventario.MENSAL, StatusInventario.AGENDADO);
        inv.setEscopo(EscopoInventario.CATEGORIA);
        inv.setEscopoId(7L);
        when(repository.buscarComBloqueio(1L)).thenReturn(Optional.of(inv));
        when(categoriaRepository.existsById(7L)).thenReturn(true);
        when(componenteRepository.listarPorCategoria(7L)).thenReturn(List.of(resistor, capacitor));

        service.iniciar(1L);

        ArgumentCaptor<List<ItemInventario>> captor = ArgumentCaptor.forClass(List.class);
        verify(itemRepository).saveAll(captor.capture());
        assertEquals(2, captor.getValue().size());
        assertEquals(100, captor.getValue().get(0).getQuantidadeInicial());
        assertEquals(StatusInventario.EM_CONTAGEM, inv.getStatus());
    }

    @Test
    void escopoSemComponentesNaoInicia() {
        Inventario inv = inventario(TipoInventario.PERIODICO, PeriodicidadeInventario.MENSAL, StatusInventario.AGENDADO);
        inv.setEscopo(EscopoInventario.SETOR);
        inv.setEscopoId(3L);
        when(repository.buscarComBloqueio(1L)).thenReturn(Optional.of(inv));
        when(setorRepository.existsById(3L)).thenReturn(true);
        when(componenteRepository.listarPorSetor(3L)).thenReturn(List.of());

        IllegalArgumentException erro = assertThrows(IllegalArgumentException.class, () -> service.iniciar(1L));

        assertTrue(erro.getMessage().contains("não há o que contar"));
        assertEquals(StatusInventario.AGENDADO, inv.getStatus());
        verify(itemRepository, never()).saveAll(any());
    }

    @Test
    void setorExcluidoDepoisImpedeIniciarComMensagemClara() {
        Inventario inv = inventario(TipoInventario.PERIODICO, PeriodicidadeInventario.MENSAL, StatusInventario.AGENDADO);
        inv.setEscopo(EscopoInventario.SETOR);
        inv.setEscopoId(3L);
        when(repository.buscarComBloqueio(1L)).thenReturn(Optional.of(inv));
        when(setorRepository.existsById(3L)).thenReturn(false);

        IllegalArgumentException erro = assertThrows(IllegalArgumentException.class, () -> service.iniciar(1L));

        assertEquals("O setor deste inventário não existe mais.", erro.getMessage());
    }

    // ---------- contagem e divergências ----------

    @Test
    void contagemInvalidaNaoSalvaNada() {
        Inventario inv = inventario(TipoInventario.PONTUAL, null, StatusInventario.EM_CONTAGEM);
        ItemInventario a = item(inv, resistor, null);
        ItemInventario b = item(inv, capacitor, null);
        a.setId(1L);
        b.setId(2L);
        when(repository.buscarComBloqueio(1L)).thenReturn(Optional.of(inv));
        when(itemRepository.listarPorInventario(1L)).thenReturn(List.of(a, b));

        Map<Long, Integer> contagens = new HashMap<>();
        contagens.put(1L, 90);
        contagens.put(2L, -4);   // inválido

        assertThrows(IllegalArgumentException.class, () -> service.registrarContagens(1L, contagens));

        assertNull(a.getQuantidadeContada());
        assertNull(b.getQuantidadeContada());
        verify(itemRepository, never()).save(any());
    }

    @Test
    void contagemValidaEGravadaEVazioLimpaOItem() {
        Inventario inv = inventario(TipoInventario.PONTUAL, null, StatusInventario.EM_CONTAGEM);
        ItemInventario a = item(inv, resistor, 5);
        ItemInventario b = item(inv, capacitor, null);
        a.setId(1L);
        b.setId(2L);
        when(repository.buscarComBloqueio(1L)).thenReturn(Optional.of(inv));
        when(itemRepository.listarPorInventario(1L)).thenReturn(List.of(a, b));

        Map<Long, Integer> contagens = new HashMap<>();
        contagens.put(1L, null);   // limpou
        contagens.put(2L, 48);

        service.registrarContagens(1L, contagens);

        assertNull(a.getQuantidadeContada());
        assertEquals(48, b.getQuantidadeContada());
    }

    @Test
    void divergenciasComparamComOEstoqueAtualEAvisamSeEleMudou() {
        Inventario inv = inventario(TipoInventario.PONTUAL, null, StatusInventario.EM_CONTAGEM);
        ItemInventario igual = item(inv, resistor, 100);
        ItemInventario falta = item(inv, capacitor, 45);
        falta.setQuantidadeInicial(60);   // o estoque era 60 quando a contagem começou e hoje é 50
        ItemInventario pendente = item(inv, componente(12L, "LED", 10), null);

        ResumoDivergencias resumo = service.montarDivergencias(List.of(igual, falta, pendente));

        assertEquals(1, resumo.semDivergencia());
        assertEquals(1, resumo.naoContados().size());
        assertEquals(1, resumo.divergentes().size());
        assertEquals(-5, resumo.divergentes().get(0).diferenca());
        assertTrue(resumo.divergentes().get(0).estoqueMudou());
    }
}
