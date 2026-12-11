package br.com.stocknex.componentes.relatorio;

// Uma coluna do relatório. Colunas numéricas ficam alinhadas à direita.
public record Coluna(String titulo, boolean numerica) {
    public static Coluna texto(String titulo) {
        return new Coluna(titulo, false);
    }

    public static Coluna numero(String titulo) {
        return new Coluna(titulo, true);
    }
}
