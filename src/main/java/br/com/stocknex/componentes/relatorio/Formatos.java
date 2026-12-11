package br.com.stocknex.componentes.relatorio;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

// Transforma as células dos relatórios em texto no padrão brasileiro (tela e PDF)
public final class Formatos {
    private static final Locale PT_BR = Locale.of("pt", "BR");
    private static final DateTimeFormatter DATA = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATA_HORA = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private Formatos() {}

    public static String texto(Object valor) {
        if (valor == null) return "—";
        if (valor instanceof BigDecimal dinheiro) return moeda(dinheiro);
        if (valor instanceof Integer || valor instanceof Long) return NumberFormat.getIntegerInstance(PT_BR).format(valor);
        if (valor instanceof Double decimal) {
            NumberFormat formato = NumberFormat.getNumberInstance(PT_BR);
            formato.setMinimumFractionDigits(0);
            formato.setMaximumFractionDigits(1);
            return formato.format(decimal);
        }
        if (valor instanceof LocalDateTime dataHora) return dataHora.format(DATA_HORA);
        if (valor instanceof LocalDate data) return data.format(DATA);
        return String.valueOf(valor);
    }

    // De 2 a 4 casas decimais (resistores custam frações de centavo): R$ 1.234,56 ou R$ 0,0125
    public static String moeda(BigDecimal valor) {
        NumberFormat formato = NumberFormat.getNumberInstance(PT_BR);
        formato.setMinimumFractionDigits(2);
        formato.setMaximumFractionDigits(4);
        return "R$ " + formato.format(valor);
    }

    public static String dataHora(LocalDateTime dataHora) {
        return dataHora.format(DATA_HORA);
    }

    public static String data(LocalDate data) {
        return data.format(DATA);
    }
}
