package br.com.stocknex.componentes.relatorio;

import java.util.Iterator;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.function.IntFunction;

// Lê as linhas de um relatório grande em páginas (uma consulta por página),
// em vez de carregar o banco inteiro na memória.
public class LinhasPaginadas implements Iterable<List<Object>> {
    private final int tamanhoPagina;
    private final IntFunction<List<List<Object>>> buscarPagina;

    // buscarPagina recebe o número da página (começando em 0) e devolve as linhas dela
    public LinhasPaginadas(int tamanhoPagina, IntFunction<List<List<Object>>> buscarPagina) {
        this.tamanhoPagina = tamanhoPagina;
        this.buscarPagina = buscarPagina;
    }

    @Override
    public Iterator<List<Object>> iterator() {
        return new Iterator<>() {
            private int proximaPagina = 0;
            private List<List<Object>> atual = List.of();
            private int posicao = 0;
            private boolean ultimaPaginaLida = false;

            @Override
            public boolean hasNext() {
                // Busca a próxima página só quando a atual acabou
                while (posicao >= atual.size() && !ultimaPaginaLida) {
                    atual = buscarPagina.apply(proximaPagina++);
                    posicao = 0;
                    if (atual.size() < tamanhoPagina) ultimaPaginaLida = true;   // página incompleta = a última
                }
                return posicao < atual.size();
            }

            @Override
            public List<Object> next() {
                if (!hasNext()) throw new NoSuchElementException();
                return atual.get(posicao++);
            }
        };
    }
}

