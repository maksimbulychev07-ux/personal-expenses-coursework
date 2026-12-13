package ru.spbgut.expenses.repository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import ru.spbgut.expenses.model.Expense;
import ru.spbgut.expenses.model.ExpenseCategory;

import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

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
}
