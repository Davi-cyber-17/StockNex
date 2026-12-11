package br.com.stocknex.componentes.repository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import br.com.stocknex.componentes.model.Movimentacao;
import br.com.stocknex.componentes.model.TipoMovimentacao;

public interface MovimentacaoRepository extends JpaRepository<Movimentacao, Long> {
    // Histórico de um componente, da movimentação mais recente para a mais antiga
    List<Movimentacao> findByComponenteIdOrderByDataHoraDesc(Long componenteId);

    // --- Novo (Fase 3): gráficos e relatórios ---
    // As consultas devolvem só números e textos (nada de entidades), por isso podem ser lidas
    // aos poucos, sem acumular objetos na memória. O período é [de, ate): "ate" não entra.

    // Movimentações de um período, mais recentes primeiro. Colunas de cada linha:
    // 0 dataHora, 1 código, 2 nome, 3 tipo, 4 origem, 5 quantidade, 6 saldoAnterior, 7 saldoApos, 8 observação
    @Query("select m.dataHora, c.codigo, c.nome, m.tipo, m.origem, m.quantidade, m.saldoAnterior, m.saldoApos, m.observacao "
            + "from Movimentacao m join m.componente c "
            + "where m.dataHora >= :de and m.dataHora < :ate and m.tipo in :tipos "
            + "order by m.dataHora desc, m.id desc")
    List<Object[]> listarPorPeriodo(@Param("de") LocalDateTime de, @Param("ate") LocalDateTime ate,
                                    @Param("tipos") Collection<TipoMovimentacao> tipos, Pageable pagina);

    @Query("select count(m) from Movimentacao m "
            + "where m.dataHora >= :de and m.dataHora < :ate and m.tipo in :tipos")
    long contarPorPeriodo(@Param("de") LocalDateTime de, @Param("ate") LocalDateTime ate,
                          @Param("tipos") Collection<TipoMovimentacao> tipos);

    // Consumo por mês. Colunas: 0 ano, 1 mês, 2 soma das quantidades
    @Query("select year(m.dataHora), month(m.dataHora), sum(m.quantidade) from Movimentacao m "
            + "where m.tipo in :tipos and m.dataHora >= :de and m.dataHora < :ate "
            + "group by year(m.dataHora), month(m.dataHora)")
    List<Object[]> somarPorMes(@Param("de") LocalDateTime de, @Param("ate") LocalDateTime ate,
                               @Param("tipos") Collection<TipoMovimentacao> tipos);

    // Consumo por componente, do maior para o menor. Colunas: 0 código, 1 nome, 2 soma das quantidades, 3 nº de movimentações
    @Query("select c.codigo, c.nome, sum(m.quantidade), count(m) from Movimentacao m join m.componente c "
            + "where m.tipo in :tipos and m.dataHora >= :de and m.dataHora < :ate "
            + "group by c.id, c.codigo, c.nome order by sum(m.quantidade) desc, c.codigo")
    List<Object[]> somarPorComponente(@Param("de") LocalDateTime de, @Param("ate") LocalDateTime ate,
                                      @Param("tipos") Collection<TipoMovimentacao> tipos);

    // Componentes com mais movimentações desde uma data (use a página para limitar o top N).
    // Colunas: 0 código, 1 nome, 2 nº de movimentações
    @Query("select c.codigo, c.nome, count(m) from Movimentacao m join m.componente c "
            + "where m.dataHora >= :de group by c.id, c.codigo, c.nome order by count(m) desc, c.codigo")
    List<Object[]> maisMovimentados(@Param("de") LocalDateTime de, Pageable pagina);

    // Últimas movimentações de um componente (use a página para limitar quantas) - tela de detalhe do item
    @Query("select m from Movimentacao m where m.componente.id = :componenteId order by m.dataHora desc, m.id desc")
    List<Movimentacao> listarUltimas(@Param("componenteId") Long componenteId, Pageable pagina);
}
