package br.com.stocknex.componentes.service;

import br.com.stocknex.componentes.model.*;
import br.com.stocknex.componentes.service.MapaAlmoxarifadoService.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

// Testa só a montagem da árvore do mapa (sem banco de dados)
class MapaAlmoxarifadoServiceTest {

    private MapaAlmoxarifadoService service;
    private Setor setorA, setorVazio;
    private Estante estante;
    private Prateleira prateleira;
    private Gaveta gaveta1, gaveta2;

    @BeforeEach
    void preparar() {
        // montarMapa não usa os repositórios, então podem ser nulos aqui
        service = new MapaAlmoxarifadoService(null, null, null, null, null);

        setorA = setor(1L, "Setor A");
        setorVazio = setor(2L, "Setor B");
        estante = new Estante();
        estante.setId(10L); estante.setNome("Estante 01"); estante.setSetor(setorA);
        prateleira = new Prateleira();
        prateleira.setId(20L); prateleira.setNome("Prateleira 1"); prateleira.setEstante(estante);
        gaveta1 = gaveta(30L, "Gaveta 1");
        gaveta2 = gaveta(31L, "Gaveta 2");
    }

    private Setor setor(Long id, String nome) {
        Setor s = new Setor();
        s.setId(id); s.setNome(nome);
        return s;
    }

    private Gaveta gaveta(Long id, String nome) {
        Gaveta g = new Gaveta();
        g.setId(id); g.setNome(nome); g.setPrateleira(prateleira);
        return g;
    }

    private Componente componente(String codigo, Gaveta g) {
        Componente c = new Componente();
        c.setCodigo(codigo); c.setGaveta(g);
        return c;
    }

    @Test
    void componenteApareceSomenteNaSuaGaveta() {
        Componente r1 = componente("R-1", gaveta1);
        Componente r2 = componente("R-2", gaveta1);
        Componente c1 = componente("C-1", gaveta2);

        List<SetorMapa> mapa = service.montarMapa(List.of(setorA), List.of(estante), List.of(prateleira),
                List.of(gaveta1, gaveta2), List.of(r1, r2, c1));

        List<GavetaMapa> gavetas = mapa.get(0).estantes().get(0).prateleiras().get(0).gavetas();
        assertEquals(2, gavetas.size());
        assertEquals(List.of(r1, r2), gavetas.get(0).componentes());
        assertEquals(List.of(c1), gavetas.get(1).componentes());
    }

    @Test
    void gavetaVaziaESetorSemEstantesTambemAparecem() {
        List<SetorMapa> mapa = service.montarMapa(List.of(setorA, setorVazio), List.of(estante),
                List.of(prateleira), List.of(gaveta1), List.of());

        assertEquals(2, mapa.size());
        assertTrue(mapa.get(0).estantes().get(0).prateleiras().get(0).gavetas().get(0).componentes().isEmpty());
        assertTrue(mapa.get(1).estantes().isEmpty());
    }

    @Test
    void caminhoDaGavetaMostraTodosOsNiveis() {
        assertEquals("Setor A / Estante 01 / Prateleira 1 / Gaveta 1", gaveta1.getCaminho());
    }
}