package br.com.stocknex.componentes.service;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Transforma o resultado de consultas "[id, quantidade]" em um mapa id -> quantidade
public final class ContagemUtil {
    private ContagemUtil() {}

    public static Map<Long, Long> paraMapa(List<Object[]> linhas) {
        Map<Long, Long> mapa = new HashMap<>();
        for (Object[] linha : linhas) {
            mapa.put((Long) linha[0], (Long) linha[1]);
        }
        return mapa;
    }
}