package com.pharmapack.qms.report;

import com.pharmapack.qms.report.Report.*;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Writes reports as one .xlsx file, one sheet each. Numbers and dates stay real numbers and dates, so they can be summed and
 * filtered. Text is always written as text, so a batch number or remark that starts with "=" cannot run as a formula.
 */
final class ExcelWriter {

    /** Title, period, author, then an empty row. */
    static final int HEADER_ROW = 4;

    private ExcelWriter() {}

    static byte[] write(List<Report> reports, String user, LocalDateTime now) {
        try (XSSFWorkbook book = new XSSFWorkbook(); ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            Styles styles = new Styles(book);
            reports.forEach(r -> sheet(book.createSheet(r.sheet()), r, styles, user, now));
            book.write(out);
            return out.toByteArray();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static String period(LocalDate from, LocalDate to) {
        if (from == null && to == null) return "all dates";
        if (from == null) return "until " + to;
        return to == null ? "from " + from : from + " to " + to;
    }

    private static void sheet(Sheet sheet, Report r, Styles styles, String user, LocalDateTime now) {
        Cell title = sheet.createRow(0).createCell(0);
        title.setCellValue(r.title());
        title.setCellStyle(styles.title);
        sheet.createRow(1).createCell(0).setCellValue("Period: " + period(r.from(), r.to()) + " (by " + r.dateBasis() + ")");
        sheet.createRow(2).createCell(0).setCellValue("Generated " + now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")) + " by " + user
                + ". Training system, not validated for GMP use.");

        int columns = r.columns().size();
        Row head = sheet.createRow(HEADER_ROW);
        int[] width = new int[columns];
        for (int c = 0; c < columns; c++) {
            Cell cell = head.createCell(c);
            cell.setCellValue(r.columns().get(c).name());
            cell.setCellStyle(styles.header);
            width[c] = r.columns().get(c).name().length() + 3; // room for the filter button
        }
        int n = HEADER_ROW;
        for (List<Object> values : r.rows()) {
            Row row = sheet.createRow(++n);
            for (int c = 0; c < columns; c++) {
                Object v = values.get(c);
                if (v == null) continue;
                fill(row.createCell(c), v, r.columns().get(c).kind(), styles);
                width[c] = Math.max(width[c], v instanceof LocalDateTime ? 16 : v.toString().length());
            }
        }
        if (r.rows().isEmpty()) sheet.createRow(HEADER_ROW + 1).createCell(0).setCellValue("No records in this period.");

        // autoSizeColumn needs fonts, which a server container may not have.
        for (int c = 0; c < columns; c++) sheet.setColumnWidth(c, (Math.min(width[c], 50) + 2) * 256);
        sheet.createFreezePane(0, HEADER_ROW + 1);
        sheet.setAutoFilter(new CellRangeAddress(HEADER_ROW, Math.max(n, HEADER_ROW + 1), 0, columns - 1));
        sheet.setRepeatingRows(new CellRangeAddress(HEADER_ROW, HEADER_ROW, -1, -1));
        sheet.setFitToPage(true);
        sheet.getPrintSetup().setLandscape(true);
        sheet.getPrintSetup().setFitWidth((short) 1);
        sheet.getPrintSetup().setFitHeight((short) 0);
    }

    private static void fill(Cell cell, Object value, Kind kind, Styles styles) {
        switch (value) {
            case LocalDate d -> { cell.setCellValue(d); cell.setCellStyle(styles.date); }
            case LocalDateTime t -> { cell.setCellValue(t); cell.setCellStyle(styles.dateTime); }
            case Number x -> {
                cell.setCellValue(x.doubleValue());
                boolean whole = new BigDecimal(x.toString()).stripTrailingZeros().scale() <= 0;
                cell.setCellStyle(kind == Kind.PERCENT ? styles.percent : whole ? styles.whole : styles.decimal);
            }
            default -> cell.setCellValue(value.toString());
        }
    }

    private static final class Styles {
        final CellStyle title, header, date, dateTime, whole, decimal, percent;

        Styles(Workbook book) {
            Font big = book.createFont();
            big.setBold(true);
            big.setFontHeightInPoints((short) 14);
            title = book.createCellStyle();
            title.setFont(big);
            Font white = book.createFont();
            white.setBold(true);
            white.setColor(IndexedColors.WHITE.getIndex());
            header = book.createCellStyle();
            header.setFont(white);
            header.setFillForegroundColor(IndexedColors.DARK_BLUE.getIndex());
            header.setFillPattern(FillPatternType.SOLID_FOREGROUND);
            date = format(book, "yyyy-mm-dd");
            dateTime = format(book, "yyyy-mm-dd hh:mm");
            whole = format(book, "#,##0");
            decimal = format(book, "#,##0.0##");
            percent = format(book, "0.00");
        }

        private static CellStyle format(Workbook book, String pattern) {
            CellStyle s = book.createCellStyle();
            s.setDataFormat(book.createDataFormat().getFormat(pattern));
            return s;
        }
    }
}
