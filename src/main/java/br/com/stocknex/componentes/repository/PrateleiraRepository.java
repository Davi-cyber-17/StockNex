package br.com.stocknex.componentes.repository;

import br.com.stocknex.componentes.model.Prateleira;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface PrateleiraRepository extends JpaRepository<Prateleira, Long> {
    // Nome repetido dentro do mesmo pai
    boolean existsByEstanteIdAndNomeIgnoreCase(Long estanteId, String nome);
    boolean existsByEstanteIdAndNomeIgnoreCaseAndIdNot(Long estanteId, String nome, Long id);

    // Quantos filhos o pai tem (para bloquear a exclusão)
    long countByEstanteId(Long estanteId);

    // Lista já trazendo os pais (JOIN FETCH), sem consultas repetidas
    @Query("select p from Prateleira p join fetch p.estante e join fetch e.setor s order by s.nome, e.nome, p.nome")
    List<Prateleira> listarComCaminho();

    // Para as telas de lista: [id do pai, quantidade de filhos]
    @Query("select x.estante.id, count(x) from Prateleira x group by x.estante.id")
    List<Object[]> contarPorEstante();
}