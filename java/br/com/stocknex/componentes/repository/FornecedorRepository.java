package br.com.stocknex.componentes.repository;

import br.com.stocknex.componentes.model.Fornecedor;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface FornecedorRepository extends JpaRepository<Fornecedor, Long> {
    boolean existsByNomeIgnoreCase(String nome);
    boolean existsByNomeIgnoreCaseAndIdNot(String nome, Long id);

    List<Fornecedor> findAllByOrderByNomeAsc();
}