package br.com.stocknex.componentes.repository;

import br.com.stocknex.componentes.model.Componente;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ComponenteRepository extends JpaRepository<Componente, Long> {
    List<Componente> findByNomeContainingIgnoreCaseOrCodigoContainingIgnoreCase(String nome, String codigo);
    boolean existsByCodigo(String codigo);
    boolean existsByCodigoAndIdNot(String codigo, Long id);

    // --- Novo (Fase 1.1): categorias ---

    // Lista com busca e filtro de categoria, já trazendo a categoria junto (JOIN FETCH, sem N+1).
    // busca = "" não filtra por texto; categoriaId = 0 não filtra por categoria.
    @Query("select c from Componente c left join fetch c.categoria cat "
            + "where (:busca = '' or locate(lower(:busca), lower(c.nome)) > 0 "
            + "or locate(lower(:busca), lower(c.codigo)) > 0) "
            + "and (:categoriaId = 0L or cat.id = :categoriaId) "
            + "order by c.id")
    List<Componente> filtrar(@Param("busca") String busca, @Param("categoriaId") Long categoriaId);

    // Quantos componentes usam uma categoria (para bloquear a exclusão)
    long countByCategoriaId(Long categoriaId);

    // Para a tela de categorias: [id da categoria, quantidade de componentes]
    @Query("select c.categoria.id, count(c) from Componente c where c.categoria is not null group by c.categoria.id")
    List<Object[]> contarPorCategoria();

    // --- Novo (Fase 1.2): localização estruturada ---

    // Quantos componentes estão em uma gaveta (para bloquear a exclusão)
    long countByGavetaId(Long gavetaId);

    // Componentes que ainda usam só o texto de localização
    long countByGavetaIsNull();

    // Para a lista de gavetas: [id da gaveta, quantidade de componentes]
    @Query("select c.gaveta.id, count(c) from Componente c where c.gaveta is not null group by c.gaveta.id")
    List<Object[]> contarPorGaveta();

    // Para o mapa do almoxarifado: componentes que têm gaveta
    @Query("select c from Componente c join fetch c.gaveta order by c.codigo")
    List<Componente> listarComGaveta();

    // --- Novo (Fase 2.1): montagem de produtos ---

    // Busca os componentes TRAVANDO as linhas (PESSIMISTIC_WRITE) até o fim da transação, para duas
    // montagens ao mesmo tempo não gastarem o mesmo saldo. Ordenado por id para evitar impasse (deadlock).
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select c from Componente c where c.id in :ids order by c.id")
    List<Componente> buscarComBloqueio(@Param("ids") Collection<Long> ids);

    // --- Novo (Fase 2.2): componentes de cada escopo de inventário ---

    // Componentes que têm gaveta dentro de um setor (o texto livre de localização não diz o setor)
    @Query("select c from Componente c where c.gaveta.prateleira.estante.setor.id = :setorId order by c.codigo")
    List<Componente> listarPorSetor(@Param("setorId") Long setorId);

    @Query("select c from Componente c where c.categoria.id = :categoriaId order by c.codigo")
    List<Componente> listarPorCategoria(@Param("categoriaId") Long categoriaId);

    // --- Novo (Fase 3): gráficos e relatórios ---

    // Inventário atual lido em páginas, só com números e textos (sem entidades na memória).
    // Colunas: 0 código, 1 nome, 2 categoria (nulo se não tem), 3 localização, 4 quantidade, 5 mínimo, 6 máximo
    @Query("select c.codigo, c.nome, cat.nome, c.localizacao, c.quantidade, c.estoqueMinimo, c.estoqueMaximo "
            + "from Componente c left join c.categoria cat order by c.codigo")
    List<Object[]> listarInventario(Pageable pagina);

    // Itens abaixo do mínimo (mesma regra do status "Abaixo do mínimo" do componente)
    @Query("select c from Componente c left join fetch c.categoria where c.quantidade < c.estoqueMinimo order by c.codigo")
    List<Componente> listarAbaixoDoMinimo();

    // Estoque por categoria. Colunas: 0 nome da categoria (nulo = sem categoria), 1 soma das quantidades, 2 nº de itens
    @Query("select cat.nome, sum(c.quantidade), count(c) from Componente c left join c.categoria cat "
            + "group by cat.id, cat.nome order by sum(c.quantidade) desc")
    List<Object[]> somarPorCategoria();

    // --- Novo (Fase 4): etiquetas e leitor de código ---

    // Procura pelo código do componente, sem diferenciar maiúsculas de minúsculas
    Optional<Componente> findByCodigoIgnoreCase(String codigo);
}