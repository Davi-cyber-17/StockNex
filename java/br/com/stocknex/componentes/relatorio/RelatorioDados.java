package br.com.stocknex.componentes.relatorio;

import java.util.ArrayList;
import java.util.List;

// O formato único de todos os relatórios: título, colunas, linhas e um resumo.
// A tela, o PDF e o Excel desenham a mesma estrutura, por isso não há telas duplicadas.
//
// Cada célula de uma linha é um objeto simples: texto, número (Integer/Long/Double),
// dinheiro (BigDecimal), data (LocalDate/LocalDateTime) ou nulo.
// As linhas são um Iterable: nos relatórios grandes elas são lidas aos poucos do banco.
public record RelatorioDados(String titulo, String subtitulo, List<Coluna> colunas, long totalLinhas,
                             Iterable<List<Object>> linhas, List<String> resumo) {

    // Só as primeiras linhas (para a prévia na tela); não lê o relatório inteiro
    public List<List<Object>> primeiras(int limite) {
        List<List<Object>> primeiras = new ArrayList<>();
        for (List<Object> linha : linhas) {
            if (primeiras.size() >= limite) break;
            primeiras.add(linha);
        }
        return primeiras;
    }
}
