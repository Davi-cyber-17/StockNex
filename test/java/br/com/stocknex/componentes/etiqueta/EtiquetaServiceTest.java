package br.com.stocknex.componentes.etiqueta;

import br.com.stocknex.componentes.etiqueta.EtiquetaService.Conteudo;
import br.com.stocknex.componentes.etiqueta.EtiquetaService.Etiqueta;
import br.com.stocknex.componentes.model.Componente;
import br.com.stocknex.componentes.repository.ComponenteRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

// Testa a montagem das etiquetas (sem banco de dados)
@ExtendWith(MockitoExtension.class)
class EtiquetaServiceTest {

    private static final String BASE = "http://192.168.0.10:8080";

    @Mock private ComponenteRepository componenteRepository;

    private EtiquetaService service;

    @BeforeEach
    void preparar() {
        service = new EtiquetaService(componenteRepository);
    }

    private Componente componente(Long id, String codigo) {
        Componente c = new Componente();
        c.setId(id);
        c.setCodigo(codigo);
        c.setNome("Componente " + codigo);
        c.setLocalizacao("Gaveta " + id);
        return c;
    }

    // ---------- endereço do sistema ----------

    @Test
    void enderecoValidoPerdeABarraFinal() {
        assertEquals("http://192.168.0.10:8080", EtiquetaService.normalizarEndereco(" http://192.168.0.10:8080/ "));
        assertEquals("https://estoque.empresa.com.br", EtiquetaService.normalizarEndereco("https://estoque.empresa.com.br"));
    }

    @Test
    void enderecoInvalidoERecusado() {
        assertThrows(IllegalArgumentException.class, () -> EtiquetaService.normalizarEndereco("192.168.0.10:8080"));
        assertThrows(IllegalArgumentException.class, () -> EtiquetaService.normalizarEndereco("ftp://servidor"));
        assertThrows(IllegalArgumentException.class, () -> EtiquetaService.normalizarEndereco("http://com espaco"));
        assertThrows(IllegalArgumentException.class, () -> EtiquetaService.normalizarEndereco("http://a\"onload=x"));
        assertThrows(IllegalArgumentException.class, () -> EtiquetaService.normalizarEndereco(null));
        assertThrows(IllegalArgumentException.class, () -> EtiquetaService.normalizarEndereco("http://" + "a".repeat(200)));
    }

    // ---------- montagem ----------

    @Test
    void oQrAbreATelaDeDetalheDoItem() {
        when(componenteRepository.findAllById(any())).thenReturn(List.of(componente(5L, "R-001")));

        Etiqueta etiqueta = service.montar(List.of(5L), Conteudo.AMBOS, 1, BASE + "/").get(0);

        assertEquals(CodigoSvg.qr("http://192.168.0.10:8080/componentes/5"), etiqueta.qrSvg());
        assertEquals(CodigoSvg.barras("R-001"), etiqueta.barrasSvg());
        assertEquals("R-001", etiqueta.codigo());
        assertEquals("Gaveta 5", etiqueta.local());
        assertNull(etiqueta.aviso());
    }

    @Test
    void asCopiasRepetemAEtiquetaEFicamOrdenadasPorCodigo() {
        when(componenteRepository.findAllById(any())).thenReturn(List.of(componente(2L, "B-2"), componente(1L, "A-1")));

        List<Etiqueta> etiquetas = service.montar(List.of(1L, 2L), Conteudo.QR, 3, BASE);

        assertEquals(6, etiquetas.size());
        assertEquals("A-1", etiquetas.get(0).codigo());
        assertEquals("A-1", etiquetas.get(2).codigo());
        assertEquals("B-2", etiquetas.get(3).codigo());
        assertNull(etiquetas.get(0).barrasSvg());
    }

    @Test
    void codigoComAcentoSaiSoComQrEComAviso() {
        when(componenteRepository.findAllById(any())).thenReturn(List.of(componente(1L, "Resistência")));

        Etiqueta etiqueta = service.montar(List.of(1L), Conteudo.AMBOS, 1, BASE).get(0);

        assertNotNull(etiqueta.qrSvg());
        assertNull(etiqueta.barrasSvg());
        assertTrue(etiqueta.aviso().contains("só o QR"));
    }

    @Test
    void soBarrasNaoPrecisaDeEnderecoENaoGeraQr() {
        when(componenteRepository.findAllById(any())).thenReturn(List.of(componente(1L, "R-001")));

        Etiqueta etiqueta = service.montar(List.of(1L), Conteudo.BARRAS, 1, null).get(0);

        assertNull(etiqueta.qrSvg());
        assertNotNull(etiqueta.barrasSvg());
    }

    @Test
    void comQrOEnderecoEObrigatorio() {
        when(componenteRepository.findAllById(any())).thenReturn(List.of(componente(1L, "R-001")));

        assertThrows(IllegalArgumentException.class, () -> service.montar(List.of(1L), Conteudo.QR, 1, ""));
    }

    // ---------- limites ----------

    @Test
    void copiasForaDeUmAcinquentaSaoRecusadas() {
        assertThrows(IllegalArgumentException.class, () -> service.montar(List.of(1L), Conteudo.QR, 0, BASE));
        assertThrows(IllegalArgumentException.class, () -> service.montar(List.of(1L), Conteudo.QR, 51, BASE));
    }

    @Test
    void maisDe500EtiquetasNaMesmaImpressaoSaoRecusadas() {
        List<Componente> muitos = new ArrayList<>();
        for (long i = 1; i <= 51; i++) muitos.add(componente(i, "C-" + i));
        when(componenteRepository.findAllById(any())).thenReturn(muitos);
        List<Long> ids = LongStream.rangeClosed(1, 51).boxed().toList();

        IllegalArgumentException erro = assertThrows(IllegalArgumentException.class,
                () -> service.montar(ids, Conteudo.QR, 10, BASE));   // 51 x 10 = 510

        assertTrue(erro.getMessage().contains("500"));
    }

    @Test
    void selecaoVaziaOuSemItensEncontradosERecusada() {
        assertThrows(IllegalArgumentException.class, () -> service.selecionados(null));
        assertThrows(IllegalArgumentException.class, () -> service.selecionados(List.of()));

        when(componenteRepository.findAllById(any())).thenReturn(List.of());
        assertThrows(IllegalArgumentException.class, () -> service.selecionados(List.of(99L)));
    }
}
