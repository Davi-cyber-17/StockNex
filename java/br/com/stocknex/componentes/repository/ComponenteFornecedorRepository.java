package br.com.stocknex.componentes.repository;

import br.com.stocknex.componentes.model.ComponenteFornecedor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Collection;

public interface ComponenteFornecedorRepository extends JpaRepository<ComponenteFornecedor, Long> {
    // O fornecedor já está vinculado a este componente?
    boolean existsByComponenteIdAndFornecedorId(Long componenteId, Long fornecedorId);

    // Para bloquear exclusões
    long countByComponenteId(Long componenteId);
    long countByFornecedorId(Long fornecedorId);

    // Vínculos de um componente (preferencial primeiro), já trazendo o fornecedor (JOIN FETCH)
    @Query("select v from ComponenteFornecedor v join fetch v.fornecedor f "
            + "where v.componente.id = :componenteId order by v.preferencial desc, f.nome")
    List<ComponenteFornecedor> listarPorComponente(@Param("componenteId") Long componenteId);

    // Para a lista de fornecedores: [id do fornecedor, quantidade de componentes]
    @Query("select v.fornecedor.id, count(v) from ComponenteFornecedor v group by v.fornecedor.id")
    List<Object[]> contarPorFornecedor();

    // Vínculos preferenciais de todos os componentes (um por componente), com o fornecedor já carregado.
    // Usado no cálculo do valor em estoque.
    @Query("select v from ComponenteFornecedor v join fetch v.fornecedor where v.preferencial = true")
    List<ComponenteFornecedor> listarPreferenciais();

    // --- Novo (Fase 2.3): ações em lote ---

    // Dos ids recebidos, quais componentes têm fornecedor vinculado (uma consulta só, sem N+1)
    @Query("select distinct v.componente.id from ComponenteFornecedor v where v.componente.id in :ids")
    List<Long> idsComVinculo(@Param("ids") Collection<Long> ids);
}
