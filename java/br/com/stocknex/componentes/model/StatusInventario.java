package br.com.stocknex.componentes.model;

// Etapas de um inventário: AGENDADO -> EM_CONTAGEM -> FECHADO (ou CANCELADO)
public enum StatusInventario {
    AGENDADO("Agendado"),
    EM_CONTAGEM("Em contagem"),
    FECHADO("Fechado"),
    CANCELADO("Cancelado");

    private final String rotulo;

    StatusInventario(String rotulo) { this.rotulo = rotulo; }

    public String getRotulo() { return rotulo; }
}
