package com.pharmapack.qms.report;

import com.pharmapack.qms.report.Report.*;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class ExcelWriterTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 23, 18, 30);

    private static Report report(String sheet, List<List<Object>> rows) {
        return new Report(sheet + " report", sheet, "work date", LocalDate.of(2026, 12, 1), null, List.of(new Column("Batch", Kind.TEXT),
                new Column("Day", Kind.DATE), new Column("Good", Kind.NUMBER), new Column("Yield %", Kind.PERCENT)), rows);
    }

    private static Workbook read(Report... reports) throws Exception {
        return new XSSFWorkbook(new ByteArrayInputStream(ExcelWriter.write(List.of(reports), "lead", NOW)));
    }

    @Test
    void numbersAndDatesStayNumbersAndDates() throws Exception {
        try (Workbook book = read(report("Yield", List.of(Arrays.asList("B-1", LocalDate.of(2026, 12, 1), new BigDecimal("970.000"), new BigDecimal("97.98")))))) {
            Row row = book.getSheet("Yield").getRow(ExcelWriter.HEADER_ROW + 1);
            assertEquals("B-1", row.getCell(0).getStringCellValue());
            assertEquals(LocalDate.of(2026, 12, 1), row.getCell(1).getLocalDateTimeCellValue().toLocalDate());
            assertTrue(DateUtil.isCellDateFormatted(row.getCell(1)));
            assertEquals(970, row.getCell(2).getNumericCellValue());
            assertEquals("970", new DataFormatter(Locale.US).formatCellValue(row.getCell(2)));
            assertEquals("97.98", new DataFormatter(Locale.US).formatCellValue(row.getCell(3)));
        }
    }

    @Test
    void textIsNeverAFormula() throws Exception {
        try (Workbook book = read(report("Yield", List.of(Arrays.asList("=1+1", null, null, null))))) {
            Cell cell = book.getSheet("Yield").getRow(ExcelWriter.HEADER_ROW + 1).getCell(0);
            assertEquals(CellType.STRING, cell.getCellType());
            assertEquals("=1+1", cell.getStringCellValue());
        }
    }

    @Test
    void everyReportHasItsOwnSheetAndSaysWhoMadeIt() throws Exception {
        try (Workbook book = read(report("Batches", List.of()), report("Yield", List.of()))) {
            assertEquals(2, book.getNumberOfSheets());
            Sheet sheet = book.getSheet("Batches");
            assertEquals("Period: from 2026-12-01 (by work date)", sheet.getRow(1).getCell(0).getStringCellValue());
            assertTrue(sheet.getRow(2).getCell(0).getStringCellValue().startsWith("Generated 2026-12-23 18:30 by lead"));
            assertEquals("No records in this period.", sheet.getRow(ExcelWriter.HEADER_ROW + 1).getCell(0).getStringCellValue());
        }
    }
}
