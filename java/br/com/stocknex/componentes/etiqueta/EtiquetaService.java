package br.com.stocknex.componentes.etiqueta;

import br.com.stocknex.componentes.model.Componente;
import br.com.stocknex.componentes.repository.ComponenteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.regex.Pattern;

// Monta as etiquetas (texto + QR code + código de barras) dos componentes escolhidos.
@Service
public class EtiquetaService {
    public static final int LIMITE_ETIQUETAS = 500;
    public static final int LIMITE_COPIAS = 50;
    private static final Pattern ENDERECO = Pattern.compile("^https?://[^\\s\"'<>]+$");

    // O que sai em cada etiqueta
    public enum Conteudo {
        QR, BARRAS, AMBOS;

        boolean temQr() { return this != BARRAS; }

        boolean temBarras() { return this != QR; }
    }

    // qrSvg e barrasSvg são nulos quando não se aplicam; aviso explica o que faltou
    public record Etiqueta(String codigo, String nome, String local, String qrSvg, String barrasSvg, String aviso) {}

    private final ComponenteRepository componenteRepository;

    public EtiquetaService(ComponenteRepository componenteRepository) {
        this.componenteRepository = componenteRepository;
    }

    // Componentes escolhidos que ainda existem, ordenados pelo código (para a tela de opções)
    @Transactional(readOnly = true)
    public List<Componente> selecionados(Collection<Long> ids) {
        List<Long> unicos = validarIds(ids);
        List<Componente> componentes = new ArrayList<>(componenteRepository.findAllById(unicos));
        componentes.sort(Comparator.comparing(Componente::getCodigo));
        if (componentes.isEmpty()) throw new IllegalArgumentException("Nenhum dos componentes escolhidos foi encontrado.");
        return componentes;
    }

    @Transactional(readOnly = true)
    public List<Etiqueta> montar(Collection<Long> ids, Conteudo conteudo, int copias, String enderecoDoSistema) {
        if (copias < 1 || copias > LIMITE_COPIAS) {
            throw new IllegalArgumentException("Informe de 1 a " + LIMITE_COPIAS + " cópias por item.");
        }
        List<Componente> componentes = selecionados(ids);
        if ((long) componentes.size() * copias > LIMITE_ETIQUETAS) {
            throw new IllegalArgumentException("São no máximo " + LIMITE_ETIQUETAS
                    + " etiquetas por impressão (itens x cópias). Diminua a seleção ou as cópias.");
        }
        String base = conteudo.temQr() ? normalizarEndereco(enderecoDoSistema) : null;

        List<Etiqueta> etiquetas = new ArrayList<>();
        for (Componente c : componentes) {
            Etiqueta etiqueta = etiquetaDe(c, conteudo, base);
            for (int i = 0; i < copias; i++) etiquetas.add(etiqueta);   // as cópias reaproveitam o mesmo desenho
        }
        return etiquetas;
    }

    private Etiqueta etiquetaDe(Componente c, Conteudo conteudo, String base) {
        String qr = conteudo.temQr() ? CodigoSvg.qr(textoDoQr(base, c.getId())) : null;
        String barras = null;
        String aviso = null;
        if (conteudo.temBarras()) {
            try {
                barras = CodigoSvg.barras(c.getCodigo());
            } catch (IllegalArgumentException e) {
                aviso = qr != null
                        ? "O código tem caracteres que o código de barras não aceita; saiu só o QR."
                        : "O código tem caracteres que o código de barras não aceita.";
            }
        }
        return new Etiqueta(c.getCodigo(), c.getNome(), c.getLocalizacao(), qr, barras, aviso);
    }

    // O QR abre direto a tela de detalhe do item
    public static String textoDoQr(String base, Long id) {
        return base + "/componentes/" + id;
    }

    // Aceita só endereços http(s) sem espaços; tira a barra final (http://192.168.0.10:8080/ -> sem a última barra)
    public static String normalizarEndereco(String texto) {
        String endereco = texto == null ? "" : texto.trim();
        while (endereco.endsWith("/")) endereco = endereco.substring(0, endereco.length() - 1);
        if (endereco.length() > 200 || !ENDERECO.matcher(endereco).matches()) {
            throw new IllegalArgumentException("Informe o endereço do sistema começando com http:// ou https:// "
                    + "(ex.: http://192.168.0.10:8080).");
        }
        return endereco;
    }

    private List<Long> validarIds(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) throw new IllegalArgumentException("Selecione pelo menos um componente.");
        LinkedHashSet<Long> unicos = new LinkedHashSet<>(ids);
        unicos.remove(null);
        if (unicos.isEmpty()) throw new IllegalArgumentException("Selecione pelo menos um componente.");
        if (unicos.size() > LIMITE_ETIQUETAS) {
            throw new IllegalArgumentException("Selecione no máximo " + LIMITE_ETIQUETAS + " componentes por vez.");
        }
        return new ArrayList<>(unicos);
    }
}