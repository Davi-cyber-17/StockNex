package br.com.stocknex.componentes.relatorio;

import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellStyle;
import org.apache.poi.ss.usermodel.DataFormat;
import org.apache.poi.ss.usermodel.FillPatternType;
import org.apache.poi.ss.usermodel.Font;
import org.apache.poi.ss.usermodel.IndexedColors;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.ss.util.WorkbookUtil;
import org.apache.poi.xssf.streaming.SXSSFWorkbook;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.io.OutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

// Escreve um RelatorioDados em um arquivo Excel (.xlsx).
// Usa SXSSFWorkbook (modo "streaming"): só uma janela de linhas fica na memória,
// então relatórios com muitas linhas não estouram a memória.
@Component
public class ExportadorExcel {
    public static final int LINHA_DO_CABECALHO = 4;   // 0 título, 1 subtítulo, 2 geração, 3 em branco, 4 cabeçalho

    public static final String TIPO_ARQUIVO = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    public void exportar(RelatorioDados dados, String geradoEm, OutputStream saida) throws IOException {
        try (SXSSFWorkbook pasta = new SXSSFWorkbook(100)) {
            Sheet aba = pasta.createSheet(WorkbookUtil.createSafeSheetName(dados.titulo()));
            Estilos estilos = new Estilos(pasta);

            escreverTexto(aba, 0, dados.titulo(), estilos.titulo);
            escreverTexto(aba, 1, dados.subtitulo(), null);
            escreverTexto(aba, 2, geradoEm, null);

            // cabeçalho
            List<Coluna> colunas = dados.colunas();
            Row cabecalho = aba.createRow(LINHA_DO_CABECALHO);
            for (int i = 0; i < colunas.size(); i++) {
                Cell celula = cabecalho.createCell(i);
                celula.setCellValue(colunas.get(i).titulo());
                celula.setCellStyle(estilos.cabecalho);
            }

            // linhas
            int numeroLinha = LINHA_DO_CABECALHO + 1;
            for (List<Object> linha : dados.linhas()) {
                Row row = aba.createRow(numeroLinha++);
                for (int i = 0; i < linha.size(); i++) {
                    escreverCelula(row.createCell(i), linha.get(i), estilos);
                }
            }

            // resumo no fim
            numeroLinha++;
            for (String linhaResumo : dados.resumo()) {
                escreverTexto(aba, numeroLinha++, linhaResumo, estilos.negrito);
            }

            // cabeçalho fixo, filtro e larguras
            aba.createFreezePane(0, LINHA_DO_CABECALHO + 1);
            if (!colunas.isEmpty()) {
                aba.setAutoFilter(new CellRangeAddress(LINHA_DO_CABECALHO, LINHA_DO_CABECALHO, 0, colunas.size() - 1));
            }
            for (int i = 0; i < colunas.size(); i++) {
                int caracteres = colunas.get(i).numerica()
                        ? Math.max(12, colunas.get(i).titulo().length() + 4)
                        : Math.min(45, Math.max(20, colunas.get(i).titulo().length() + 6));
                aba.setColumnWidth(i, caracteres * 256);
            }

            pasta.write(saida);
        }
    }

    private void escreverTexto(Sheet aba, int numeroLinha, String texto, CellStyle estilo) {
        Cell celula = aba.createRow(numeroLinha).createCell(0);
        celula.setCellValue(texto == null ? "" : texto);
        if (estilo != null) celula.setCellStyle(estilo);
    }

    // Números e datas viram células de verdade no Excel (dá para somar, filtrar e ordenar)
    private void escreverCelula(Cell celula, Object valor, Estilos estilos) {
        if (valor == null) {
            celula.setCellValue("—");
        } else if (valor instanceof Integer || valor instanceof Long) {
            celula.setCellValue(((Number) valor).doubleValue());
            celula.setCellStyle(estilos.inteiro);
        } else if (valor instanceof BigDecimal dinheiro) {
            celula.setCellValue(dinheiro.doubleValue());
            celula.setCellStyle(estilos.dinheiro);
        } else if (valor instanceof Double decimal) {
            celula.setCellValue(decimal);
            celula.setCellStyle(estilos.decimal);
        } else if (valor instanceof LocalDateTime dataHora) {
            celula.setCellValue(dataHora);
            celula.setCellStyle(estilos.dataHora);
        } else if (valor instanceof LocalDate data) {
            celula.setCellValue(data);
            celula.setCellStyle(estilos.data);
        } else {
            celula.setCellValue(String.valueOf(valor));
        }
    }

    // Os estilos são criados uma vez só (o Excel limita a quantidade de estilos por arquivo)
    private static class Estilos {
        final CellStyle titulo;
        final CellStyle cabecalho;
        final CellStyle negrito;
        final CellStyle inteiro;
        final CellStyle dinheiro;
        final CellStyle decimal;
        final CellStyle data;
        final CellStyle dataHora;

        Estilos(SXSSFWorkbook pasta) {
            DataFormat formato = pasta.createDataFormat();

            Font fonteTitulo = pasta.createFont();
            fonteTitulo.setBold(true);
            fonteTitulo.setFontHeightInPoints((short) 14);
            titulo = pasta.createCellStyle();
            titulo.setFont(fonteTitulo);

            Font fonteNegrito = pasta.createFont();
            fonteNegrito.setBold(true);
            negrito = pasta.createCellStyle();
            negrito.setFont(fonteNegrito);

            cabecalho = pasta.createCellStyle();
            cabecalho.setFont(fonteNegrito);
            cabecalho.setFillForegroundColor(IndexedColors.GREY_25_PERCENT.getIndex());
            cabecalho.setFillPattern(FillPatternType.SOLID_FOREGROUND);

            inteiro = pasta.createCellStyle();
            inteiro.setDataFormat(formato.getFormat("#,##0"));
            dinheiro = pasta.createCellStyle();
            dinheiro.setDataFormat(formato.getFormat("\"R$\" #,##0.00##"));
            decimal = pasta.createCellStyle();
            decimal.setDataFormat(formato.getFormat("#,##0.0"));
            data = pasta.createCellStyle();
            data.setDataFormat(formato.getFormat("dd/mm/yyyy"));
            dataHora = pasta.createCellStyle();
            dataHora.setDataFormat(formato.getFormat("dd/mm/yyyy hh:mm"));
        }
    }
}

