package br.com.stocknex.componentes.model;

// Pontual: uma contagem avulsa. Periódico: repete sozinho (ver PeriodicidadeInventario).
public enum TipoInventario {
    PONTUAL("Pontual"),
    PERIODICO("Periódico");

    private final String rotulo;

    TipoInventario(String rotulo) { this.rotulo = rotulo; }

    public String getRotulo() { return rotulo; }
}
