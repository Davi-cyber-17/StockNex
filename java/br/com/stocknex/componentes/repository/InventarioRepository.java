package br.com.stocknex.componentes.repository;

import br.com.stocknex.componentes.model.Inventario;
import br.com.stocknex.componentes.model.StatusInventario;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface InventarioRepository extends JpaRepository<Inventario, Long> {
    // Lê o inventário TRAVANDO a linha até o fim da transação (impede fechar duas vezes ao mesmo tempo)
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select i from Inventario i where i.id = :id")
    Optional<Inventario> buscarComBloqueio(@Param("id") Long id);

    List<Inventario> findAllByOrderByDataPrevistaDescIdDesc();

    // Inventários ainda não encerrados com data prevista até hoje (lembrete)
    @Query("select i from Inventario i where i.status in :status and i.dataPrevista <= :hoje "
            + "order by i.dataPrevista, i.id")
    List<Inventario> listarVencidos(@Param("status") Collection<StatusInventario> status,
                                    @Param("hoje") LocalDate hoje);
}
