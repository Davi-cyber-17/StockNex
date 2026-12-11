package br.com.stocknex.componentes.etiqueta;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

// Gera QR code e código de barras de verdade (biblioteca ZXing) e confere o SVG
class CodigoSvgTest {

    @Test
    void qrCodeSaiComoSvgValido() {
        String svg = CodigoSvg.qr("http://192.168.0.10:8080/componentes/12");

        assertTrue(svg.startsWith("<svg "));
        assertTrue(svg.endsWith("</svg>"));
        assertTrue(svg.contains("viewBox=\"0 0 "));
        assertTrue(svg.contains("<path"));
        assertTrue(svg.contains("shape-rendering=\"crispEdges\""));
    }

    @Test
    void qrCodeEQuadrado() {
        String svg = CodigoSvg.qr("http://192.168.0.10:8080/componentes/12");

        java.util.regex.Matcher m = java.util.regex.Pattern.compile("viewBox=\"0 0 (\\d+) (\\d+)\"").matcher(svg);
        assertTrue(m.find());
        assertEquals(m.group(1), m.group(2));
    }

    @Test
    void omesmoTextoGeraSempreOMesmoDesenhoETextosDiferentesGeramDesenhosDiferentes() {
        assertEquals(CodigoSvg.qr("http://x/componentes/1"), CodigoSvg.qr("http://x/componentes/1"));
        assertNotEquals(CodigoSvg.qr("http://x/componentes/1"), CodigoSvg.qr("http://x/componentes/2"));
    }

    @Test
    void codigoDeBarrasTemAlturaDeUmModuloEEsticaNaVertical() {
        String svg = CodigoSvg.barras("R-0001");

        assertTrue(svg.matches("(?s).*viewBox=\"0 0 \\d+ 1\".*"));
        assertTrue(svg.contains("preserveAspectRatio=\"none\""));
        assertTrue(svg.contains("<path"));
    }

    @Test
    void codigoDeBarrasMaiorGeraDesenhoMaisLargo() {
        java.util.regex.Pattern largura = java.util.regex.Pattern.compile("viewBox=\"0 0 (\\d+) 1\"");
        java.util.regex.Matcher curto = largura.matcher(CodigoSvg.barras("A1"));
        java.util.regex.Matcher longo = largura.matcher(CodigoSvg.barras("RESISTOR-10K-0001"));

        assertTrue(curto.find() && longo.find());
        assertTrue(Integer.parseInt(longo.group(1)) > Integer.parseInt(curto.group(1)));
    }

    @Test
    void caracteresForaDoAsciiNaoSaoAceitosNoCodigoDeBarras() {
        assertThrows(IllegalArgumentException.class, () -> CodigoSvg.barras("Resistência"));
    }

    @Test
    void textoVazioOuGrandeDemaisEhRecusado() {
        assertThrows(IllegalArgumentException.class, () -> CodigoSvg.barras(""));
        assertThrows(IllegalArgumentException.class, () -> CodigoSvg.barras(null));
        assertThrows(IllegalArgumentException.class, () -> CodigoSvg.barras("A".repeat(81)));
        assertThrows(IllegalArgumentException.class, () -> CodigoSvg.qr("  "));
    }
}