package ru.spbgut.expenses.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.spbgut.expenses.model.CategoryStatistics;
import ru.spbgut.expenses.model.Expense;
import ru.spbgut.expenses.model.ExpenseCategory;
import ru.spbgut.expenses.repository.ExpenseRepository;

import java.io.IOException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class ExpenseServiceTest {

    private InMemoryExpenseRepository repository;
    private ExpenseService service;

    @BeforeEach
    void setUp() {
        repository = new InMemoryExpenseRepository();
        service = new ExpenseService(repository);
    }

    @Test
    void addExpenseSavesValidExpense() throws IOException {
        Expense expense = service.addExpense(
                new BigDecimal("1250.50"),
                ExpenseCategory.FOOD.getTitle(),
                LocalDate.now(),
                "Покупка продуктов"
        );

        assertNotNull(expense.id());
        assertEquals(new BigDecimal("1250.50"), expense.amount());
        assertEquals(1, service.getAllExpenses().size());
    }

    @Test
    void totalAmountIsCalculatedCorrectly() throws IOException {
        service.addExpense(new BigDecimal("100.00"), ExpenseCategory.FOOD.getTitle(),
                LocalDate.now(), "");
        service.addExpense(new BigDecimal("250.00"), ExpenseCategory.TRANSPORT.getTitle(),
                LocalDate.now(), "");

        assertEquals(new BigDecimal("350.00"), service.getTotalAmount());
    }

    @Test
    void categoryStatisticsContainPercentage() throws IOException {
        service.addExpense(new BigDecimal("300.00"), ExpenseCategory.FOOD.getTitle(),
                LocalDate.now(), "");
        service.addExpense(new BigDecimal("100.00"), ExpenseCategory.TRANSPORT.getTitle(),
                LocalDate.now(), "");

        CategoryStatistics food = service.getCategoryStatistics(ExpenseCategory.FOOD.getTitle());
        assertEquals(new BigDecimal("300.00"), food.totalAmount());
        assertEquals(new BigDecimal("75.00"), food.percentage());
        assertEquals(1, food.expenseCount());
    }

    @Test
    void categoryFilterReturnsOnlySelectedCategory() throws IOException {
        service.addExpense(new BigDecimal("100.00"), ExpenseCategory.FOOD.getTitle(),
                LocalDate.now(), "");
        service.addExpense(new BigDecimal("200.00"), ExpenseCategory.HEALTH.getTitle(),
                LocalDate.now(), "");

        List<Expense> filtered = service.getExpensesByCategory(ExpenseCategory.FOOD.getTitle());

        assertEquals(1, filtered.size());
        assertEquals(ExpenseCategory.FOOD.getTitle(), filtered.getFirst().category());
    }

    @Test
    void rejectsZeroAmount() {
        assertThrows(IllegalArgumentException.class,
                () -> service.addExpense(BigDecimal.ZERO, ExpenseCategory.FOOD.getTitle(),
                        LocalDate.now(), ""));
    }

    @Test
    void rejectsAmountsThatRoundToZeroWithoutSaving() throws IOException {
        assertThrows(IllegalArgumentException.class,
                () -> service.addExpense(new BigDecimal("0.004"), ExpenseCategory.FOOD.getTitle(),
                        LocalDate.of(2026, 12, 6), ""));
        assertTrue(service.getAllExpenses().isEmpty());
    }

    @Test
    void rejectsAmountsThatExceedSupportedRange() throws IOException {
        assertThrows(IllegalArgumentException.class,
                () -> service.addExpense(new BigDecimal("1e1000"), ExpenseCategory.FOOD.getTitle(),
                        LocalDate.of(2026, 12, 6), ""));
        assertTrue(service.getAllExpenses().isEmpty());
    }

    @Test
    void rejectsNegativeAmount() {
        assertThrows(IllegalArgumentException.class,
                () -> service.addExpense(new BigDecimal("-10.00"), ExpenseCategory.FOOD.getTitle(),
                        LocalDate.now(), ""));
    }

    @Test
    void rejectsUnknownCategory() {
        assertThrows(IllegalArgumentException.class,
                () -> service.addExpense(BigDecimal.ONE, "Несуществующая категория",
                        LocalDate.now(), ""));
    }

    @Test
    void rejectsMissingDate() {
        assertThrows(IllegalArgumentException.class,
                () -> service.addExpense(BigDecimal.ONE, ExpenseCategory.FOOD.getTitle(), null, ""));
    }

    @Test
    void categoryDictionaryContainsAtLeastTenItems() {
        assertTrue(ExpenseCategory.values().length >= 10);
    }

    private static class InMemoryExpenseRepository implements ExpenseRepository {
        private final List<Expense> expenses = new ArrayList<>();

        @Override
        public List<Expense> loadAll() {
            return new ArrayList<>(expenses);
        }

        @Override
        public void saveAll(List<Expense> updatedExpenses) {
            expenses.clear();
            expenses.addAll(updatedExpenses);
        }
    }
}
