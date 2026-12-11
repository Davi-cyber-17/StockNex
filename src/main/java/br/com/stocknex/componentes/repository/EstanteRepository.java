package br.com.stocknex.componentes.repository;

import br.com.stocknex.componentes.model.Estante;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface EstanteRepository extends JpaRepository<Estante, Long> {
    // Nome repetido dentro do mesmo pai
    boolean existsBySetorIdAndNomeIgnoreCase(Long setorId, String nome);
    boolean existsBySetorIdAndNomeIgnoreCaseAndIdNot(Long setorId, String nome, Long id);

    // Quantos filhos o pai tem (para bloquear a exclusão)
    long countBySetorId(Long setorId);

    // Lista já trazendo os pais (JOIN FETCH), sem consultas repetidas
    @Query("select e from Estante e join fetch e.setor s order by s.nome, e.nome")
    List<Estante> listarComCaminho();

    // Para as telas de lista: [id do pai, quantidade de filhos]
    @Query("select x.setor.id, count(x) from Estante x group by x.setor.id")
    List<Object[]> contarPorSetor();
}