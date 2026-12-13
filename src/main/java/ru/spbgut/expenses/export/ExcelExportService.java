package ru.spbgut.expenses.export;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import ru.spbgut.expenses.model.CategoryStatistics;
import ru.spbgut.expenses.model.Expense;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.ZoneId;
import java.util.List;

/**
 * Экспортирует расходы и статистику в книгу Excel формата XLSX.
 */
public class ExcelExportService {

    private static final Logger LOGGER = LogManager.getLogger(ExcelExportService.class);

    /**
     * Экспортирует все расходы и сводную статистику.
     *
     * @param expenses полный список расходов
     * @param statistics статистика по категориям
     * @param destination путь к создаваемому XLSX-файлу
     * @throws IOException если файл невозможно создать
     */
    public void exportAll(List<Expense> expenses, List<CategoryStatistics> statistics, Path destination)
            throws IOException {
        export(expenses, statistics, destination, "Все расходы");
    }

    /**
     * Экспортирует расходы выбранной категории.
     *
     * @param category выбранная категория
     * @param expenses расходы выбранной категории
     * @param statistics статистика выбранной категории
     * @param destination путь к создаваемому XLSX-файлу
     * @throws IOException если файл невозможно создать
     */
    public void exportCategory(
            String category,
            List<Expense> expenses,
            CategoryStatistics statistics,
            Path destination
    ) throws IOException {
        export(expenses, List.of(statistics), destination, "Категория: " + category);
    }

    /** Формирует книгу XLSX во временном файле и затем заменяет целевой файл.
     * @param expenses список экспортируемых расходов
     * @param statistics статистика для второго листа
     * @param destination целевой путь
     * @param reportTitle заголовок отчёта
     * @throws IOException при ошибке записи книги
     */
    private void export(
            List<Expense> expenses,
            List<CategoryStatistics> statistics,
            Path destination,
            String reportTitle
    ) throws IOException {
        if (destination == null) {
            throw new IllegalArgumentException("Не выбран файл для экспорта.");
        }

        Path absolutePath = destination.toAbsolutePath();
        Path parent = absolutePath.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        Path temporaryPath = absolutePath.resolveSibling(absolutePath.getFileName() + ".tmp");

        try (Workbook workbook = new XSSFWorkbook()) {
            CellStyle titleStyle = createTitleStyle(workbook);
            CellStyle headerStyle = createHeaderStyle(workbook);
            CellStyle amountStyle = createAmountStyle(workbook);
            CellStyle dateStyle = createDateStyle(workbook);

            createExpensesSheet(workbook, expenses, reportTitle, titleStyle, headerStyle, amountStyle, dateStyle);
            createStatisticsSheet(workbook, statistics, headerStyle, amountStyle);

            try (OutputStream outputStream = Files.newOutputStream(temporaryPath)) {
                workbook.write(outputStream);
            }
        } catch (IOException exception) {
            Files.deleteIfExists(temporaryPath);
            throw exception;
        }

        try {
            Files.move(temporaryPath, absolutePath,
                    StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (java.nio.file.AtomicMoveNotSupportedException exception) {
            Files.move(temporaryPath, absolutePath, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException exception) {
            Files.deleteIfExists(temporaryPath);
            throw exception;
        }

        LOGGER.info("Excel-файл сформирован: {}", absolutePath);
    }

    /** Создаёт лист с подробным перечнем расходов.
     * @param workbook книга Excel
     * @param expenses список расходов
     * @param title заголовок отчёта
     * @param titleStyle стиль заголовка
     * @param headerStyle стиль шапки таблицы
     * @param amountStyle формат суммы
     * @param dateStyle формат даты
     */
    private void createExpensesSheet(
            Workbook workbook,
            List<Expense> expenses,
            String title,
            CellStyle titleStyle,
            CellStyle headerStyle,
            CellStyle amountStyle,
            CellStyle dateStyle
    ) {
        Sheet sheet = workbook.createSheet("Расходы");
        Row titleRow = sheet.createRow(0);
        titleRow.createCell(0).setCellValue(title);
        titleRow.getCell(0).setCellStyle(titleStyle);
        sheet.addMergedRegion(new org.apache.poi.ss.util.CellRangeAddress(0, 0, 0, 4));

        String[] headers = {"№", "Дата", "Категория", "Сумма, руб.", "Описание"};
        Row headerRow = sheet.createRow(2);
        for (int column = 0; column < headers.length; column++) {
            Cell cell = headerRow.createCell(column);
            cell.setCellValue(headers[column]);
            cell.setCellStyle(headerStyle);
        }

        int rowIndex = 3;
        for (int index = 0; index < expenses.size(); index++) {
            Expense expense = expenses.get(index);
            Row row = sheet.createRow(rowIndex++);
            row.createCell(0).setCellValue(index + 1);

            Cell dateCell = row.createCell(1);
            dateCell.setCellValue(java.util.Date.from(
                    expense.date().atStartOfDay(ZoneId.systemDefault()).toInstant()));
            dateCell.setCellStyle(dateStyle);

            row.createCell(2).setCellValue(expense.category());

            Cell amountCell = row.createCell(3);
            amountCell.setCellValue(expense.amount().doubleValue());
            amountCell.setCellStyle(amountStyle);

            row.createCell(4).setCellValue(expense.description());
        }

        sheet.createFreezePane(0, 3);
        sheet.setAutoFilter(new org.apache.poi.ss.util.CellRangeAddress(2, Math.max(2, rowIndex - 1), 0, 4));
        sheet.setColumnWidth(0, 8 * 256);
        sheet.setColumnWidth(1, 15 * 256);
        sheet.setColumnWidth(2, 28 * 256);
        sheet.setColumnWidth(3, 18 * 256);
        sheet.setColumnWidth(4, 42 * 256);
    }

    /** Создаёт лист со статистикой по категориям.
     * @param workbook книга Excel
     * @param statistics статистика категорий
     * @param headerStyle стиль заголовков
     * @param amountStyle формат суммы
     */
    private void createStatisticsSheet(
            Workbook workbook,
            List<CategoryStatistics> statistics,
            CellStyle headerStyle,
            CellStyle amountStyle
    ) {
        Sheet sheet = workbook.createSheet("Статистика");
        String[] headers = {"Категория", "Сумма, руб.", "Количество записей", "Доля, %"};
        Row headerRow = sheet.createRow(0);

        for (int column = 0; column < headers.length; column++) {
            Cell cell = headerRow.createCell(column);
            cell.setCellValue(headers[column]);
            cell.setCellStyle(headerStyle);
        }

        int rowIndex = 1;
        for (CategoryStatistics item : statistics) {
            Row row = sheet.createRow(rowIndex++);
            row.createCell(0).setCellValue(item.category());

            Cell amountCell = row.createCell(1);
            amountCell.setCellValue(item.totalAmount().doubleValue());
            amountCell.setCellStyle(amountStyle);

            row.createCell(2).setCellValue(item.expenseCount());

            Cell percentageCell = row.createCell(3);
            percentageCell.setCellValue(item.percentage().doubleValue());
        }

        sheet.setAutoFilter(new org.apache.poi.ss.util.CellRangeAddress(0, Math.max(0, rowIndex - 1), 0, 3));
        sheet.createFreezePane(0, 1);
        sheet.setColumnWidth(0, 30 * 256);
        sheet.setColumnWidth(1, 18 * 256);
        sheet.setColumnWidth(2, 22 * 256);
        sheet.setColumnWidth(3, 14 * 256);
    }

    /** Создаёт стиль заголовка Excel-отчёта.
     * @param workbook книга Excel
     * @return стиль заголовка
     */
    private CellStyle createTitleStyle(Workbook workbook) {
        Font font = workbook.createFont();
        font.setBold(true);
        font.setFontHeightInPoints((short) 14);
        CellStyle style = workbook.createCellStyle();
        style.setFont(font);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        return style;
    }

    /** Создаёт стиль строки заголовков таблицы.
     * @param workbook книга Excel
     * @return стиль заголовков
     */
    private CellStyle createHeaderStyle(Workbook workbook) {
        Font font = workbook.createFont();
        font.setBold(true);
        font.setColor(IndexedColors.WHITE.getIndex());

        CellStyle style = workbook.createCellStyle();
        style.setFont(font);
        style.setFillForegroundColor(IndexedColors.DARK_GREEN.getIndex());
        style.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        style.setAlignment(HorizontalAlignment.CENTER);
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        style.setBorderBottom(BorderStyle.THIN);
        return style;
    }

    /** Создаёт числовой формат денежных значений.
     * @param workbook книга Excel
     * @return стиль денежной ячейки
     */
    private CellStyle createAmountStyle(Workbook workbook) {
        DataFormat dataFormat = workbook.createDataFormat();
        CellStyle style = workbook.createCellStyle();
        style.setDataFormat(dataFormat.getFormat("#,##0.00"));
        return style;
    }

    /** Создаёт формат отображения дат.
     * @param workbook книга Excel
     * @return стиль ячейки даты
     */
    private CellStyle createDateStyle(Workbook workbook) {
        DataFormat dataFormat = workbook.createDataFormat();
        CellStyle style = workbook.createCellStyle();
        style.setDataFormat(dataFormat.getFormat("dd.mm.yyyy"));
        return style;
    }
}
