package ru.spbgut.expenses.repository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.spbgut.expenses.model.Expense;
import ru.spbgut.expenses.model.ExpenseCategory;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class CsvExpenseRepositoryTest {

    @TempDir
    Path temporaryDirectory;

    @Test
    void savesAndLoadsExpenses() throws Exception {
        Path file = temporaryDirectory.resolve("expenses.csv");
        CsvExpenseRepository repository = new CsvExpenseRepository(file);
        Expense expected = new Expense(null, LocalDate.of(2026, 11, 30),
                new BigDecimal("420.75"), ExpenseCategory.FOOD.getTitle(),
                "Кафе; заказ \"на вынос\"");

        repository.saveAll(List.of(expected));
        List<Expense> loaded = repository.loadAll();

        assertEquals(1, loaded.size());
        assertEquals(expected.id(), loaded.getFirst().id());
        assertEquals(expected.amount(), loaded.getFirst().amount());
        assertEquals(expected.description(), loaded.getFirst().description());
    }

    @Test
    void returnsEmptyListWhenFileDoesNotExist() throws Exception {
        CsvExpenseRepository repository =
                new CsvExpenseRepository(temporaryDirectory.resolve("missing.csv"));

        assertTrue(repository.loadAll().isEmpty());
    }

    @Test
    void rejectsFileWithUnexpectedHeader() throws Exception {
        Path file = temporaryDirectory.resolve("wrong-header.csv");
        Files.writeString(file, "date;amount;category\n", StandardCharsets.UTF_8);

        IOException exception = assertThrows(IOException.class,
                () -> new CsvExpenseRepository(file).loadAll());

        assertTrue(exception.getMessage().contains("заголовок"));
    }

    @Test
    void reportsLineNumberForMalformedQuotedField() throws Exception {
        Path file = temporaryDirectory.resolve("malformed.csv");
        Files.writeString(file,
                "id;date;amount;category;description\n"
                        + UUID.randomUUID() + ";2026-12-01;10.00;Продукты и питание;\"незакрыто\n",
                StandardCharsets.UTF_8);

        IOException exception = assertThrows(IOException.class,
                () -> new CsvExpenseRepository(file).loadAll());

        assertTrue(exception.getMessage().contains("строки 2"));
        assertTrue(exception.getMessage().contains("Не закрыта кавычка"));
    }

    @Test
    void rejectsUnknownCategoryStoredInCsv() throws Exception {
        Path file = temporaryDirectory.resolve("unknown-category.csv");
        Files.writeString(file,
                "id;date;amount;category;description\n"
                        + UUID.randomUUID() + ";2026-12-01;10.00;Несуществующая категория;Тест\n",
                StandardCharsets.UTF_8);

        IOException exception = assertThrows(IOException.class,
                () -> new CsvExpenseRepository(file).loadAll());

        assertTrue(exception.getMessage().contains("строки 2"));
        assertTrue(exception.getMessage().contains("Категория отсутствует"));
    }
}
