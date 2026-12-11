package br.com.stocknex.componentes.relatorio;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

// A leitura em páginas deve passar por todas as linhas e só buscar uma página quando precisar
class LinhasPaginadasTest {

    private List<List<Object>> fonte(int total) {
        List<List<Object>> linhas = new ArrayList<>();
        for (int i = 0; i < total; i++) linhas.add(List.of((Object) i));
        return linhas;
    }

    private LinhasPaginadas paginadas(List<List<Object>> fonte, int tamanho, AtomicInteger buscas) {
        return new LinhasPaginadas(tamanho, pagina -> {
            buscas.incrementAndGet();
            int inicio = Math.min(pagina * tamanho, fonte.size());
            int fim = Math.min(inicio + tamanho, fonte.size());
            return fonte.subList(inicio, fim);
        });
    }

    @Test
    void passaPorTodasAsLinhasDeVariasPaginas() {
        AtomicInteger buscas = new AtomicInteger();

        int contador = 0;
        for (List<Object> linha : paginadas(fonte(2500), 1000, buscas)) {
            assertEquals(contador, linha.get(0));
            contador++;
        }

        assertEquals(2500, contador);
        assertEquals(3, buscas.get());   // páginas de 1000, 1000 e 500
    }

    @Test
    void quandoOTotalEMultiploDoTamanhoAindaTerminaCorretamente() {
        AtomicInteger buscas = new AtomicInteger();

        int contador = 0;
        for (List<Object> ignorada : paginadas(fonte(2000), 1000, buscas)) contador++;

        assertEquals(2000, contador);
        assertEquals(3, buscas.get());   // a terceira página vem vazia e encerra a leitura
    }

    @Test
    void fonteVaziaNaoDaErro() {
        AtomicInteger buscas = new AtomicInteger();

        assertFalse(paginadas(fonte(0), 1000, buscas).iterator().hasNext());
        assertEquals(1, buscas.get());
    }

    @Test
    void previaBuscaSoAPrimeiraPagina() {
        AtomicInteger buscas = new AtomicInteger();
        RelatorioDados dados = new RelatorioDados("Teste", "", List.of(Coluna.texto("N")), 5000,
                paginadas(fonte(5000), 1000, buscas), List.of());

        List<List<Object>> previa = dados.primeiras(200);

        assertEquals(200, previa.size());
        assertEquals(1, buscas.get());   // não leu as outras 4 páginas
    }
}
