package br.com.stocknex.componentes.model;

// De quanto em quanto tempo um inventário periódico se repete
public enum PeriodicidadeInventario {
    MENSAL("Mensal", 1),
    TRIMESTRAL("Trimestral", 3);

    private final String rotulo;
    private final int meses;

    PeriodicidadeInventario(String rotulo, int meses) {
        this.rotulo = rotulo;
        this.meses = meses;
    }

    public String getRotulo() { return rotulo; }
    public int getMeses() { return meses; }
}
