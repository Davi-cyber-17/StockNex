package br.com.stocknex.componentes.repository;

import br.com.stocknex.componentes.model.ItemInventario;
import br.com.stocknex.componentes.model.StatusInventario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Collection;

public interface ItemInventarioRepository extends JpaRepository<ItemInventario, Long> {
    // Itens de um inventário já com o componente (JOIN FETCH), ordenados pelo código
    @Query("select i from ItemInventario i join fetch i.componente c where i.inventario.id = :inventarioId order by c.codigo")
    List<ItemInventario> listarPorInventario(@Param("inventarioId") Long inventarioId);

    // Para a lista de inventários: [id do inventário, total de itens, itens já contados]
    @Query("select i.inventario.id, count(i), count(i.quantidadeContada) from ItemInventario i group by i.inventario.id")
    List<Object[]> contagensPorInventario();

    // O componente está em algum inventário com este status? (usado para bloquear a exclusão)
    boolean existsByComponenteIdAndInventarioStatus(Long componenteId, StatusInventario status);

    // --- Novo (Fase 2.3): ações em lote ---

    // Dos ids recebidos, quais componentes estão em algum inventário com o status informado
    @Query("select distinct i.componente.id from ItemInventario i "
            + "where i.componente.id in :ids and i.inventario.status = :status")
    List<Long> idsEmInventario(@Param("ids") Collection<Long> ids, @Param("status") StatusInventario status);
}
