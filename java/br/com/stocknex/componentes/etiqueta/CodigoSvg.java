package br.com.stocknex.componentes.etiqueta;

import com.google.zxing.BarcodeFormat;
import com.google.zxing.EncodeHintType;
import com.google.zxing.common.BitMatrix;
import com.google.zxing.oned.Code128Writer;
import com.google.zxing.qrcode.QRCodeWriter;
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel;

import java.util.EnumMap;
import java.util.Map;

// Gera QR code e código de barras (Code 128) como SVG, para imprimir sem perder nitidez.
// O SVG só contém retângulos e números (nenhum texto vindo do usuário), por isso pode ser
// colocado direto na página.
public final class CodigoSvg {
    private CodigoSvg() {}

    public static String qr(String texto) {
        if (texto == null || texto.isBlank()) throw new IllegalArgumentException("Texto do QR code vazio.");
        try {
            Map<EncodeHintType, Object> dicas = new EnumMap<>(EncodeHintType.class);
            dicas.put(EncodeHintType.MARGIN, 0);   // a margem branca fica por conta do CSS da etiqueta
            dicas.put(EncodeHintType.ERROR_CORRECTION, ErrorCorrectionLevel.M);
            dicas.put(EncodeHintType.CHARACTER_SET, "UTF-8");
            // largura e altura 0: o tamanho é o menor possível (1 módulo = 1 unidade do SVG)
            BitMatrix matriz = new QRCodeWriter().encode(texto, BarcodeFormat.QR_CODE, 0, 0, dicas);
            return montarSvg(matriz, matriz.getHeight(), "QR code", "xMidYMid meet");
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("Não foi possível gerar o QR code.", e);
        }
    }

    // O Code 128 aceita só caracteres ASCII (sem acentos) e de 1 a 80 caracteres
    public static String barras(String texto) {
        if (texto == null || texto.isBlank()) throw new IllegalArgumentException("Texto do código de barras vazio.");
        try {
            Map<EncodeHintType, Object> dicas = new EnumMap<>(EncodeHintType.class);
            dicas.put(EncodeHintType.MARGIN, 0);
            BitMatrix matriz = new Code128Writer().encode(texto, BarcodeFormat.CODE_128, 0, 1, dicas);
            // altura de 1 módulo: o SVG é esticado na vertical pelo CSS (preserveAspectRatio="none")
            return montarSvg(matriz, 1, "Código de barras", "none");
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("Não foi possível gerar o código de barras.", e);
        }
    }

    // Cada sequência de módulos pretos de uma linha vira um único retângulo no desenho
    private static String montarSvg(BitMatrix matriz, int linhas, String descricao, String proporcao) {
        int largura = matriz.getWidth();
        StringBuilder caminho = new StringBuilder();
        for (int y = 0; y < linhas; y++) {
            int x = 0;
            while (x < largura) {
                if (!matriz.get(x, y)) {
                    x++;
                    continue;
                }
                int inicio = x;
                while (x < largura && matriz.get(x, y)) x++;
                caminho.append('M').append(inicio).append(' ').append(y)
                        .append('h').append(x - inicio).append("v1h-").append(x - inicio).append('z');
            }
        }
        return "<svg xmlns=\"http://www.w3.org/2000/svg\" viewBox=\"0 0 " + largura + " " + linhas
                + "\" preserveAspectRatio=\"" + proporcao + "\" shape-rendering=\"crispEdges\" role=\"img\" aria-label=\""
                + descricao + "\"><path fill=\"#000\" d=\"" + caminho + "\"/></svg>";
    }
}