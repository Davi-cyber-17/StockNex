package br.com.stocknex.componentes.service;

import br.com.stocknex.componentes.model.ComponenteFornecedor;
import br.com.stocknex.componentes.repository.ComponenteFornecedorRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Objects;

// Regras dos vínculos componente x fornecedor.
// Principal regra: um componente tem no máximo UM fornecedor preferencial.
// Tudo é @Transactional: ou grava tudo, ou não grava nada.
@Service
public class ComponenteFornecedorService {
    private static final BigDecimal PRECO_MAXIMO = new BigDecimal("99999999");

    private final ComponenteFornecedorRepository repository;

    public ComponenteFornecedorService(ComponenteFornecedorRepository repository) {
        this.repository = repository;
    }

    // O vínculo já deve vir com componente e fornecedor preenchidos
    @Transactional
    public ComponenteFornecedor vincular(ComponenteFornecedor vinculo) {
        validar(vinculo);
        Long componenteId = vinculo.getComponente().getId();
        if (repository.existsByComponenteIdAndFornecedorId(componenteId, vinculo.getFornecedor().getId())) {
            throw new IllegalArgumentException("Este fornecedor já está vinculado a este componente.");
        }

        List<ComponenteFornecedor> atuais = repository.listarPorComponente(componenteId);
        if (atuais.isEmpty()) {
            vinculo.setPreferencial(true);          // o primeiro vínculo já nasce como preferencial
        } else if (vinculo.isPreferencial()) {
            desmarcarPreferenciais(atuais, null);   // só pode existir um preferencial
        }
        return repository.save(vinculo);
    }

    // Muda preço, prazo e link de um vínculo (o fornecedor não muda: remova e vincule de novo)
    @Transactional
    public void atualizar(Long componenteId, Long vinculoId, BigDecimal preco, Integer prazoEntregaDias, String linkCompra) {
        ComponenteFornecedor vinculo = buscar(componenteId, vinculoId);
        vinculo.setPreco(preco);
        vinculo.setPrazoEntregaDias(prazoEntregaDias);
        vinculo.setLinkCompra(linkCompra);
        validar(vinculo);
        repository.save(vinculo);
    }

    // Marca este vínculo como preferencial e desmarca o anterior (mesma transação)
    @Transactional
    public void tornarPreferencial(Long componenteId, Long vinculoId) {
        ComponenteFornecedor vinculo = buscar(componenteId, vinculoId);
        if (vinculo.isPreferencial()) return;
        desmarcarPreferenciais(repository.listarPorComponente(componenteId), vinculo.getId());
        vinculo.setPreferencial(true);
        repository.save(vinculo);
    }

    // Remove o vínculo. Se era o preferencial, nenhum outro é promovido sozinho.
    @Transactional
    public void remover(Long componenteId, Long vinculoId) {
        repository.delete(buscar(componenteId, vinculoId));
    }

    private void desmarcarPreferenciais(List<ComponenteFornecedor> atuais, Long manterId) {
        for (ComponenteFornecedor outro : atuais) {
            if (outro.isPreferencial() && !Objects.equals(outro.getId(), manterId)) {
                outro.setPreferencial(false);
                repository.save(outro);
            }
        }
    }

    private ComponenteFornecedor buscar(Long componenteId, Long vinculoId) {
        return repository.findById(vinculoId)
                .filter(v -> Objects.equals(v.getComponente().getId(), componenteId))
                .orElseThrow(() -> new IllegalArgumentException("Vínculo não encontrado."));
    }

    // Valida e ajusta preço, prazo e link
    private void validar(ComponenteFornecedor v) {
        BigDecimal preco = v.getPreco();
        if (preco != null) {
            if (preco.signum() < 0) throw new IllegalArgumentException("O preço não pode ser negativo.");
            if (preco.compareTo(PRECO_MAXIMO) > 0) throw new IllegalArgumentException("O preço informado é alto demais.");
            v.setPreco(preco.setScale(4, RoundingMode.HALF_UP));
        }
        if (v.getPrazoEntregaDias() != null && v.getPrazoEntregaDias() < 0) {
            throw new IllegalArgumentException("O prazo de entrega não pode ser negativo.");
        }
        String link = v.getLinkCompra();
        if (link == null || link.isBlank()) {
            v.setLinkCompra(null);
        } else {
            link = link.trim();
            String minusculo = link.toLowerCase();
            if (!minusculo.startsWith("http://") && !minusculo.startsWith("https://")) {
                throw new IllegalArgumentException("O link de compra deve começar com http:// ou https://.");
            }
            v.setLinkCompra(link);
        }
    }
}