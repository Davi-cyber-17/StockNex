package br.com.stocknex.componentes.repository;

import br.com.stocknex.componentes.model.Gaveta;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface GavetaRepository extends JpaRepository<Gaveta, Long> {
    // Nome repetido dentro do mesmo pai
    boolean existsByPrateleiraIdAndNomeIgnoreCase(Long prateleiraId, String nome);
    boolean existsByPrateleiraIdAndNomeIgnoreCaseAndIdNot(Long prateleiraId, String nome, Long id);

    // Quantos filhos o pai tem (para bloquear a exclusão)
    long countByPrateleiraId(Long prateleiraId);

    // Lista já trazendo os pais (JOIN FETCH), sem consultas repetidas
    @Query("select g from Gaveta g join fetch g.prateleira p join fetch p.estante e join fetch e.setor s order by s.nome, e.nome, p.nome, g.nome")
    List<Gaveta> listarComCaminho();

    // Para as telas de lista: [id do pai, quantidade de filhos]
    @Query("select x.prateleira.id, count(x) from Gaveta x group by x.prateleira.id")
    List<Object[]> contarPorPrateleira();
}