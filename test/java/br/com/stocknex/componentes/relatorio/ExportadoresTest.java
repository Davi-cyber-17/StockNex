package br.com.stocknex.componentes.relatorio;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

// Gera arquivos de verdade (em memória) e confere o conteúdo
class ExportadoresTest {

    private RelatorioDados dados(int quantidadeDeLinhas) {
        List<List<Object>> linhas = new ArrayList<>();
        for (int i = 0; i < quantidadeDeLinhas; i++) {
            linhas.add(Arrays.<Object>asList("R-" + i, "Resistor " + i, 10 + i, new BigDecimal("12.5"),
                    LocalDateTime.of(2026, 3, 10, 9, 30), 2.5, null));
        }
        return new RelatorioDados("Relatório de teste", "Período: 01/03/2026 a 31/03/2026",
                List.of(Coluna.texto("Código"), Coluna.texto("Componente"), Coluna.numero("Quantidade"),
                        Coluna.numero("Preço"), Coluna.texto("Data e hora"), Coluna.numero("Média"),
                        Coluna.texto("Observação")),
                linhas.size(), linhas, List.of("Total de itens: " + quantidadeDeLinhas));
    }

    // ---------- Excel ----------

    @Test
    void excelTemCabecalhoNumerosDatasEResumo() throws IOException {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();

        new ExportadorExcel().exportar(dados(3), "Gerado em 15/03/2026 10:00", saida);

        try (XSSFWorkbook pasta = new XSSFWorkbook(new ByteArrayInputStream(saida.toByteArray()))) {
            Sheet aba = pasta.getSheetAt(0);
            assertEquals("Relatório de teste", aba.getSheetName());
            assertEquals("Relatório de teste", aba.getRow(0).getCell(0).getStringCellValue());

            Row cabecalho = aba.getRow(ExportadorExcel.LINHA_DO_CABECALHO);
            assertEquals("Código", cabecalho.getCell(0).getStringCellValue());
            assertEquals("Quantidade", cabecalho.getCell(2).getStringCellValue());

            Row primeira = aba.getRow(ExportadorExcel.LINHA_DO_CABECALHO + 1);
            assertEquals("R-0", primeira.getCell(0).getStringCellValue());
            assertEquals(10.0, primeira.getCell(2).getNumericCellValue(), 0.0001);   // número de verdade, não texto
            assertEquals(12.5, primeira.getCell(3).getNumericCellValue(), 0.0001);
            Cell data = primeira.getCell(4);
            assertTrue(DateUtil.isCellDateFormatted(data));
            assertEquals(2.5, primeira.getCell(5).getNumericCellValue(), 0.0001);
            assertEquals("—", primeira.getCell(6).getStringCellValue());              // célula nula

            // resumo: uma linha em branco depois da última linha de dados
            Row resumo = aba.getRow(ExportadorExcel.LINHA_DO_CABECALHO + 3 + 1 + 1);
            assertEquals("Total de itens: 3", resumo.getCell(0).getStringCellValue());
        }
    }

    @Test
    void excelSemLinhasTambemFunciona() throws IOException {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();

        new ExportadorExcel().exportar(dados(0), "Gerado em 15/03/2026 10:00", saida);

        try (XSSFWorkbook pasta = new XSSFWorkbook(new ByteArrayInputStream(saida.toByteArray()))) {
            assertEquals("Código", pasta.getSheetAt(0).getRow(ExportadorExcel.LINHA_DO_CABECALHO).getCell(0).getStringCellValue());
        }
    }

    // ---------- PDF ----------

    @Test
    void pdfEUmArquivoPdfValido() throws IOException {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();

        new ExportadorPdf().exportar(dados(5), "Gerado em 15/03/2026 10:00", saida);

        byte[] bytes = saida.toByteArray();
        assertTrue(bytes.length > 500);
        assertEquals("%PDF", new String(bytes, 0, 4, StandardCharsets.ISO_8859_1));
    }

    @Test
    void pdfGrandeEnviaATabelaPorBlocosSemErro() throws IOException {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();

        new ExportadorPdf().exportar(dados(450), "Gerado em 15/03/2026 10:00", saida);   // 4 blocos de 100 + resto

        assertEquals("%PDF", new String(saida.toByteArray(), 0, 4, StandardCharsets.ISO_8859_1));
    }

    @Test
    void pdfSemLinhasMostraMensagemEmVezDeFalhar() throws IOException {
        ByteArrayOutputStream saida = new ByteArrayOutputStream();

        new ExportadorPdf().exportar(dados(0), "Gerado em 15/03/2026 10:00", saida);

        assertTrue(saida.size() > 300);
    }
}
