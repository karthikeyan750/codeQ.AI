package com.codeqai.analyzer.service;

import com.codeqai.analyzer.dto.FileReportDTO;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.*;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.util.List;

/**
 * ExcelExportService
 * ------------------
 * Generates a professional .xlsx report with one sheet per category.
 * Uses Apache POI (add dependency to pom.xml — see bottom of this file).
 */
@Service
public class ExcelExportService {

    public byte[] exportToExcel(FileReportDTO dto) throws Exception {

        XSSFWorkbook wb = new XSSFWorkbook();

        // ── Styles ────────────────────────────────────────────────
        CellStyle headerStyle = createHeaderStyle(wb);
        CellStyle titleStyle  = createTitleStyle(wb);
        CellStyle goodStyle   = createColorStyle(wb, "C6EFCE", "006100");
        CellStyle badStyle    = createColorStyle(wb, "FFC7CE", "9C0006");
        CellStyle warnStyle   = createColorStyle(wb, "FFEB9C", "9C5700");
        CellStyle normalStyle = createNormalStyle(wb);

        // ── Sheet 1: Summary ──────────────────────────────────────
        XSSFSheet summary = wb.createSheet("📊 Summary");
        summary.setColumnWidth(0, 8000);
        summary.setColumnWidth(1, 5000);

        writeTitle(summary, titleStyle, "CodeQ.AI — Code Quality Report");
        writeRow(summary, headerStyle, 2, "Metric", "Value");
        writeDataRow(summary, normalStyle, 3,  "File Name",           dto.getFileName());
        writeDataRow(summary, dto.getHealthScore() >= 70 ? goodStyle : badStyle,
                              4,  "Health Score",         dto.getHealthScore() + " / 100");
        writeDataRow(summary, normalStyle, 5,  "Total Imports",        String.valueOf(dto.getTotalPackages()));
        writeDataRow(summary, normalStyle, 6,  "Used Imports",         String.valueOf(dto.getUsedPackages()));
        writeDataRow(summary, dto.getUnusedPackages() > 0 ? badStyle : goodStyle,
                              7,  "Unused Imports",       String.valueOf(dto.getUnusedPackages()));
        writeDataRow(summary, normalStyle, 8,  "Unused %",             dto.getUnusedPercentage() + "%");
        writeDataRow(summary, normalStyle, 9,  "Dead Code Methods",    String.valueOf(safe(dto.getDeadCodeMethods())));
        writeDataRow(summary, normalStyle, 10, "Duplicate Blocks",     String.valueOf(safe(dto.getDuplicateCodes())));
        writeDataRow(summary, normalStyle, 11, "Complex Methods",      String.valueOf(safe(dto.getHighComplexityMethods())));
        writeDataRow(summary, normalStyle, 12, "Code Smells",          String.valueOf(safe(dto.getCodeSmells())));
        writeDataRow(summary, normalStyle, 13, "Unused Files",         String.valueOf(safe(dto.getUnusedFiles())));

        writeTitle2(summary, normalStyle, 15, "Penalty Breakdown");
        writeRow(summary, headerStyle, 16, "Factor", "Penalty (pts)");
        writeDataRow(summary, normalStyle, 17, "Unused Imports",   String.valueOf(dto.getPenaltyUnusedImports()) + " / 25");
        writeDataRow(summary, normalStyle, 18, "Dead Code",        String.valueOf(dto.getPenaltyDeadCode())      + " / 25");
        writeDataRow(summary, normalStyle, 19, "Complexity",       String.valueOf(dto.getPenaltyComplexity())    + " / 20");
        writeDataRow(summary, normalStyle, 20, "Code Smells",      String.valueOf(dto.getPenaltyCodeSmells())    + " / 15");
        writeDataRow(summary, normalStyle, 21, "Duplicates",       String.valueOf(dto.getPenaltyDuplicates())    + " / 15");

        // JVM stats
        writeTitle2(summary, normalStyle, 23, "JVM Stats");
        writeRow(summary, headerStyle, 24, "JVM Metric", "Value");
        writeDataRow(summary, normalStyle, 25, "Heap Used (MB)",    String.valueOf(dto.getJvmHeapUsedMB()));
        writeDataRow(summary, normalStyle, 26, "Heap Max (MB)",     String.valueOf(dto.getJvmHeapMaxMB()));
        writeDataRow(summary, normalStyle, 27, "Heap Used %",       dto.getJvmHeapUsedPercent() + "%");
        writeDataRow(summary, normalStyle, 28, "JVM Version",       dto.getJvmVersion());
        writeDataRow(summary, normalStyle, 29, "CPU Cores",         String.valueOf(dto.getAvailableProcessors()));
        writeDataRow(summary, normalStyle, 30, "Uptime (seconds)",  String.valueOf(dto.getJvmUptimeSeconds()));

        // ── Sheet 2: Dead Code ────────────────────────────────────
        writeListSheet(wb, "💀 Dead Code",       dto.getDeadCodeMethods(),       headerStyle, badStyle,  normalStyle);

        // ── Sheet 3: Code Smells ──────────────────────────────────
        writeListSheet(wb, "🐛 Code Smells",     dto.getCodeSmells(),            headerStyle, warnStyle, normalStyle);

        // ── Sheet 4: Duplicates ───────────────────────────────────
        writeListSheet(wb, "♻️ Duplicates",      dto.getDuplicateCodes(),        headerStyle, warnStyle, normalStyle);

        // ── Sheet 5: High Complexity ──────────────────────────────
        writeListSheet(wb, "🌀 Complexity",      dto.getHighComplexityMethods(), headerStyle, warnStyle, normalStyle);

        // ── Sheet 6: Unused Imports ───────────────────────────────
        writeListSheet(wb, "📦 Unused Imports",  dto.getUnusedImports(),         headerStyle, warnStyle, normalStyle);

        // ── Sheet 7: Unused Files ─────────────────────────────────
        writeListSheet(wb, "🗑️ Unused Files",   dto.getUnusedFiles(),           headerStyle, badStyle,  normalStyle);

        // ── Sheet 8: AI Suggestions ───────────────────────────────
        writeListSheet(wb, "🤖 AI Suggestions",  dto.getAiSuggestions(),         headerStyle, goodStyle, normalStyle);

        // ── Write to bytes ────────────────────────────────────────
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        wb.write(out);
        wb.close();
        return out.toByteArray();
    }

    // ──────────────────────────────────────────────────────────────
    // HELPERS
    // ──────────────────────────────────────────────────────────────

    private void writeListSheet(XSSFWorkbook wb, String sheetName, List<String> items,
            CellStyle headerStyle, CellStyle itemStyle, CellStyle normalStyle) {

        XSSFSheet sheet = wb.createSheet(sheetName);
        sheet.setColumnWidth(0, 500);
        sheet.setColumnWidth(1, 15000);

        writeRow(sheet, headerStyle, 0, "#", "Issue");

        if (items == null || items.isEmpty()) {
            writeDataRow(sheet, normalStyle, 1, "—", "✅ None detected");
            return;
        }
        for (int i = 0; i < items.size(); i++) {
            writeDataRow(sheet, itemStyle, i + 1, String.valueOf(i + 1), items.get(i));
        }
    }

    private void writeTitle(XSSFSheet sheet, CellStyle style, String title) {
        Row row = sheet.createRow(0);
        Cell cell = row.createCell(0);
        cell.setCellValue(title);
        cell.setCellStyle(style);
        sheet.addMergedRegion(new CellRangeAddress(0, 0, 0, 1));
    }

    private void writeTitle2(XSSFSheet sheet, CellStyle style, int rowNum, String title) {
        Row row = sheet.createRow(rowNum);
        Cell cell = row.createCell(0);
        cell.setCellValue("── " + title + " ──");
        cell.setCellStyle(style);
    }

    private void writeRow(XSSFSheet sheet, CellStyle style, int rowNum, String col1, String col2) {
        Row row = sheet.createRow(rowNum);
        Cell c1 = row.createCell(0); c1.setCellValue(col1); c1.setCellStyle(style);
        Cell c2 = row.createCell(1); c2.setCellValue(col2); c2.setCellStyle(style);
    }

    private void writeDataRow(XSSFSheet sheet, CellStyle style, int rowNum, String col1, String col2) {
        Row row = sheet.createRow(rowNum);
        Cell c1 = row.createCell(0); c1.setCellValue(col1); c1.setCellStyle(style);
        Cell c2 = row.createCell(1); c2.setCellValue(col2); c2.setCellStyle(style);
    }

    private CellStyle createHeaderStyle(XSSFWorkbook wb) {
        CellStyle style = wb.createCellStyle();
        XSSFFont font = wb.createFont();
        font.setBold(true); font.setFontHeightInPoints((short) 11);
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.INDIGO.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        font.setColor(IndexedColors.WHITE.getIndex());
        style.setBorderBottom(BorderStyle.THIN);
        return style;
    }

    private CellStyle createTitleStyle(XSSFWorkbook wb) {
        CellStyle style = wb.createCellStyle();
        XSSFFont font = wb.createFont();
        font.setBold(true); font.setFontHeightInPoints((short) 14);
        style.setFont(font);
        return style;
    }

    private CellStyle createNormalStyle(XSSFWorkbook wb) {
        CellStyle style = wb.createCellStyle();
        style.setBorderBottom(BorderStyle.THIN);
        style.setBorderLeft(BorderStyle.THIN);
        style.setBorderRight(BorderStyle.THIN);
        style.setWrapText(true);
        return style;
    }

    private CellStyle createColorStyle(XSSFWorkbook wb, String bgHex, String fgHex) {
        XSSFCellStyle style = wb.createCellStyle();
        style.setFillForegroundColor(new XSSFColor(hexToBytes(bgHex), null));
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        XSSFFont font = wb.createFont();
        font.setColor(new XSSFColor(hexToBytes(fgHex), null));
        style.setFont(font);
        style.setBorderBottom(BorderStyle.THIN);
        style.setWrapText(true);
        return style;
    }

    private byte[] hexToBytes(String hex) {
        int r = Integer.parseInt(hex.substring(0, 2), 16);
        int g = Integer.parseInt(hex.substring(2, 4), 16);
        int b = Integer.parseInt(hex.substring(4, 6), 16);
        return new byte[]{(byte) r, (byte) g, (byte) b};
    }

    private int safe(List<?> list) {
        return list == null ? 0 : list.size();
    }
}

/*
 ═══════════════════════════════════════════════════════════
  ADD THIS TO pom.xml inside <dependencies>:

  <dependency>
      <groupId>org.apache.poi</groupId>
      <artifactId>poi-ooxml</artifactId>
      <version>5.2.5</version>
  </dependency>
 ═══════════════════════════════════════════════════════════
*/
