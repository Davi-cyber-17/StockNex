package br.com.stocknex.componentes.repository;

import br.com.stocknex.componentes.model.ItemBom;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Collection;

public interface ItemBomRepository extends JpaRepository<ItemBom, Long> {
    // O componente já está na BOM deste produto?
    boolean existsByProdutoIdAndComponenteId(Long produtoId, Long componenteId);

    // Para bloquear exclusões (como o par produto+componente é único, contar itens = contar produtos)
    long countByProdutoId(Long produtoId);
    long countByComponenteId(Long componenteId);

    // Itens de um produto já com o componente (JOIN FETCH), ordenados pelo código do componente
    @Query("select i from ItemBom i join fetch i.componente c where i.produto.id = :produtoId order by c.codigo")
    List<ItemBom> listarPorProduto(@Param("produtoId") Long produtoId);

    // Só os itens, sem carregar os componentes (a montagem busca os componentes com bloqueio)
    List<ItemBom> findByProdutoIdOrderById(Long produtoId);

    // Para a lista de produtos: todos os itens de uma vez (sem N+1)
    @Query("select i from ItemBom i join fetch i.componente c join fetch i.produto p order by p.id, c.codigo")
    List<ItemBom> listarTodosComComponente();

    // --- Novo (Fase 2.3): ações em lote ---

    // Dos ids recebidos, quais componentes estão na BOM de algum produto
    @Query("select distinct i.componente.id from ItemBom i where i.componente.id in :ids")
    List<Long> idsComItens(@Param("ids") Collection<Long> ids);
}
