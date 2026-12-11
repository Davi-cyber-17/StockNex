package br.com.stocknex.componentes.model;

// Quais componentes entram na contagem
public enum EscopoInventario {
    TODOS("Todos os componentes"),
    SETOR("Por setor"),
    CATEGORIA("Por categoria");

    private final String rotulo;

    EscopoInventario(String rotulo) { this.rotulo = rotulo; }

    public String getRotulo() { return rotulo; }
}
