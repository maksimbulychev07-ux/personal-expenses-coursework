package ru.spbgut.expenses.export;

import org.apache.poi.ss.usermodel.WorkbookFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.spbgut.expenses.model.CategoryStatistics;
import ru.spbgut.expenses.model.Expense;
import ru.spbgut.expenses.model.ExpenseCategory;
import ru.spbgut.expenses.repository.CsvExpenseRepository;
import ru.spbgut.expenses.service.ExpenseService;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ExcelExportServiceTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void exportsAllAndFilteredExpensesPreservingDatesAmountsAndPercentages() throws Exception {
        Path csv = temporaryDirectory.resolve("expenses.csv");
        ExpenseService service = new ExpenseService(new CsvExpenseRepository(csv));
        String food = ExpenseCategory.FOOD.getTitle();
        String transport = ExpenseCategory.TRANSPORT.getTitle();
        LocalDate first = LocalDate.of(2026, 12, 5);
        LocalDate second = first.plusDays(1);
        LocalDate third = first.plusDays(2);
        service.addExpense(new BigDecimal("100.00"), food, first, "Продукты");
        service.addExpense(new BigDecimal("50.00"), food, second, "Хлеб");
        service.addExpense(new BigDecimal("150.00"), transport, third, "Проезд");

        ExpenseService reopened = new ExpenseService(new CsvExpenseRepository(csv));
        assertEquals(new BigDecimal("300.00"), reopened.getTotalAmount());

        Path all = temporaryDirectory.resolve("all.xlsx");
        Path filtered = temporaryDirectory.resolve("filtered.xlsx");
        ExcelExportService export = new ExcelExportService();
        export.exportAll(reopened.getAllExpenses(), reopened.getCategoryStatistics(), all);
        export.exportCategory(food, reopened.getExpensesByCategory(food), reopened.getCategoryStatistics(food), filtered);

        try (var workbook = WorkbookFactory.create(all.toFile())) {
            var rows = workbook.getSheet("Расходы");
            assertEquals(5, rows.getLastRowNum());
            assertExpenseRow(rows.getRow(3), third, transport, 150.0);
            assertExpenseRow(rows.getRow(4), second, food, 50.0);
            assertExpenseRow(rows.getRow(5), first, food, 100.0);
            var statistics = workbook.getSheet("Статистика");
            assertEquals(50.0, statistics.getRow(1).getCell(3).getNumericCellValue());
            assertEquals(50.0, statistics.getRow(2).getCell(3).getNumericCellValue());
        }
        try (var workbook = WorkbookFactory.create(filtered.toFile())) {
            var rows = workbook.getSheet("Расходы");
            assertEquals(4, rows.getLastRowNum());
            assertExpenseRow(rows.getRow(3), second, food, 50.0);
            assertExpenseRow(rows.getRow(4), first, food, 100.0);
            var statistics = workbook.getSheet("Статистика");
            assertEquals(1, statistics.getLastRowNum());
            assertEquals(food, statistics.getRow(1).getCell(0).getStringCellValue());
            assertEquals(150.0, statistics.getRow(1).getCell(1).getNumericCellValue());
            assertEquals(50.0, statistics.getRow(1).getCell(3).getNumericCellValue());
        }
    }

    private static void assertExpenseRow(org.apache.poi.ss.usermodel.Row row,
                                         LocalDate expectedDate, String expectedCategory, double expectedAmount) {
        assertEquals(expectedDate, row.getCell(1).getLocalDateTimeCellValue().toLocalDate());
        assertEquals(expectedCategory, row.getCell(2).getStringCellValue());
        assertEquals(expectedAmount, row.getCell(3).getNumericCellValue());
    }

    @Test
    void exportsExpensesAndStatisticsToXlsx() throws Exception {
        Expense expense = new Expense(null, LocalDate.now(), new BigDecimal("99.90"),
                ExpenseCategory.FOOD.getTitle(), "Тест");
        CategoryStatistics statistics = new CategoryStatistics(
                ExpenseCategory.FOOD.getTitle(),
                new BigDecimal("99.90"),
                1,
                new BigDecimal("100.00")
        );
        Path file = temporaryDirectory.resolve("report.xlsx");

        new ExcelExportService().exportAll(List.of(expense), List.of(statistics), file);

        assertTrue(Files.exists(file));
        try (var workbook = WorkbookFactory.create(file.toFile())) {
            assertEquals("Расходы", workbook.getSheetAt(0).getSheetName());
            assertEquals("Статистика", workbook.getSheetAt(1).getSheetName());
            assertEquals(1, workbook.getSheetAt(0).getRow(3).getCell(0).getNumericCellValue());
        }
    }
}
