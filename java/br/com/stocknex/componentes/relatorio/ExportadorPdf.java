package br.com.stocknex.componentes.relatorio;

import com.lowagie.text.Document;
import com.lowagie.text.DocumentException;
import com.lowagie.text.Element;
import com.lowagie.text.Font;
import com.lowagie.text.FontFactory;
import com.lowagie.text.PageSize;
import com.lowagie.text.Paragraph;
import com.lowagie.text.Phrase;
import com.lowagie.text.Rectangle;
import com.lowagie.text.pdf.ColumnText;
import com.lowagie.text.pdf.PdfContentByte;
import com.lowagie.text.pdf.PdfPCell;
import com.lowagie.text.pdf.PdfPTable;
import com.lowagie.text.pdf.PdfPageEventHelper;
import com.lowagie.text.pdf.PdfWriter;
import org.springframework.stereotype.Component;

import java.awt.Color;
import java.io.IOException;
import java.io.OutputStream;
import java.util.List;

// Escreve um RelatorioDados em PDF (OpenPDF). A tabela é enviada ao documento por blocos de linhas,
// então relatórios longos não precisam caber inteiros na memória.
@Component
public class ExportadorPdf {
    public static final String TIPO_ARQUIVO = "application/pdf";
    private static final int LINHAS_POR_BLOCO = 100;

    private static final Font FONTE_MARCA = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9, Font.BOLD, new Color(37, 99, 235));
    private static final Font FONTE_TITULO = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 15);
    private static final Font FONTE_TEXTO = FontFactory.getFont(FontFactory.HELVETICA, 9);
    private static final Font FONTE_NEGRITO = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 9);
    private static final Font FONTE_SUAVE = FontFactory.getFont(FontFactory.HELVETICA, 8, Font.NORMAL, Color.GRAY);
    private static final Font FONTE_TABELA = FontFactory.getFont(FontFactory.HELVETICA, 8);
    private static final Font FONTE_CABECALHO = FontFactory.getFont(FontFactory.HELVETICA_BOLD, 8);

    public void exportar(RelatorioDados dados, String geradoEm, OutputStream saida) throws IOException {
        List<Coluna> colunas = dados.colunas();
        // Muitas colunas: página deitada
        Rectangle pagina = colunas.size() > 6 ? PageSize.A4.rotate() : PageSize.A4;
        Document documento = new Document(pagina, 28, 28, 32, 40);

        try {
            PdfWriter escritor = PdfWriter.getInstance(documento, saida);
            escritor.setPageEvent(new NumeroDePagina());
            documento.open();

            documento.add(new Paragraph("StockNex • Gestão inteligente de estoque e componentes", FONTE_MARCA));
            documento.add(new Paragraph(dados.titulo(), FONTE_TITULO));
            if (dados.subtitulo() != null && !dados.subtitulo().isBlank()) {
                documento.add(new Paragraph(dados.subtitulo(), FONTE_TEXTO));
            }
            documento.add(new Paragraph(geradoEm, FONTE_SUAVE));
            for (String linhaResumo : dados.resumo()) {
                documento.add(new Paragraph(linhaResumo, FONTE_NEGRITO));
            }

            PdfPTable tabela = new PdfPTable(colunas.size());
            tabela.setWidthPercentage(100);
            tabela.setWidths(pesosDasColunas(colunas));
            tabela.setSpacingBefore(10);
            tabela.setHeaderRows(1);        // o cabeçalho se repete em cada página
            tabela.setComplete(false);      // a tabela é enviada aos poucos (ver o laço abaixo)

            for (Coluna coluna : colunas) {
                PdfPCell celula = new PdfPCell(new Phrase(coluna.titulo(), FONTE_CABECALHO));
                celula.setBackgroundColor(new Color(219, 234, 254));
                celula.setPadding(4);
                celula.setHorizontalAlignment(coluna.numerica() ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
                tabela.addCell(celula);
            }

            int quantidade = 0;
            for (List<Object> linha : dados.linhas()) {
                for (int i = 0; i < colunas.size(); i++) {
                    Object valor = i < linha.size() ? linha.get(i) : null;
                    PdfPCell celula = new PdfPCell(new Phrase(Formatos.texto(valor), FONTE_TABELA));
                    celula.setPadding(3);
                    celula.setHorizontalAlignment(colunas.get(i).numerica() ? Element.ALIGN_RIGHT : Element.ALIGN_LEFT);
                    tabela.addCell(celula);
                }
                quantidade++;
                if (quantidade % LINHAS_POR_BLOCO == 0) {
                    documento.add(tabela);   // envia o bloco pronto e libera a memória
                }
            }

            if (quantidade == 0) {
                PdfPCell vazio = new PdfPCell(new Phrase("Nenhum registro encontrado.", FONTE_TABELA));
                vazio.setColspan(colunas.size());
                vazio.setPadding(6);
                tabela.addCell(vazio);
            }

            tabela.setComplete(true);
            documento.add(tabela);
            documento.close();
        } catch (DocumentException e) {
            throw new IOException("Não foi possível gerar o PDF.", e);
        }
    }

    // Colunas numéricas mais estreitas; colunas de texto com títulos longos, mais largas
    private float[] pesosDasColunas(List<Coluna> colunas) {
        float[] pesos = new float[colunas.size()];
        for (int i = 0; i < pesos.length; i++) {
            Coluna coluna = colunas.get(i);
            pesos[i] = coluna.numerica() ? 1.2f : (coluna.titulo().length() >= 10 ? 2.8f : 2.0f);
        }
        return pesos;
    }

    // Escreve "StockNex • Página N" no rodapé de cada página
    private static class NumeroDePagina extends PdfPageEventHelper {
        @Override
        public void onEndPage(PdfWriter escritor, Document documento) {
            PdfContentByte conteudo = escritor.getDirectContent();
            ColumnText.showTextAligned(conteudo, Element.ALIGN_CENTER,
                    new Phrase("StockNex • Página " + escritor.getPageNumber(), FONTE_SUAVE),
                    (documento.right() + documento.left()) / 2, documento.bottom() - 20, 0);
        }
    }
}
