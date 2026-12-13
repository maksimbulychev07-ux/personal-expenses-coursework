package ru.spbgut.expenses.service;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.spbgut.expenses.model.CategoryStatistics;
import ru.spbgut.expenses.model.Expense;
import ru.spbgut.expenses.model.ExpenseCategory;
import ru.spbgut.expenses.repository.ExpenseRepository;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * Сервис, содержащий прикладную логику учёта личных расходов.
 */
public class ExpenseService {

    private static final Logger LOGGER = LogManager.getLogger(ExpenseService.class);
    private static final BigDecimal HUNDRED = new BigDecimal("100");

    private final ExpenseRepository repository;

    /**
     * Создаёт сервис с заданным хранилищем.
     *
     * @param repository объект хранения расходов
     */
    public ExpenseService(ExpenseRepository repository) {
        this.repository = Objects.requireNonNull(repository, "Хранилище не должно быть null.");
    }

    /**
     * Добавляет расход и сохраняет обновлённый список.
     *
     * @param amount сумма расхода
     * @param category категория из справочника
     * @param date дата совершения расхода
     * @param description дополнительное описание
     * @return созданная запись
     * @throws IOException если не удалось сохранить данные
     */
    public Expense addExpense(BigDecimal amount, String category, LocalDate date, String description)
            throws IOException {
        validateExpenseInput(amount, category, date);

        List<Expense> expenses = new ArrayList<>(repository.loadAll());
        Expense expense = new Expense(null, date, amount, category, description);
        expenses.add(expense);
        repository.saveAll(expenses);

        LOGGER.info("Добавлен расход: {} руб., категория '{}', дата {}",
                expense.amount(), expense.category(), expense.date());
        return expense;
    }

    /**
     * Возвращает все расходы, отсортированные от новых к старым.
     *
     * @return отсортированный список расходов
     * @throws IOException если хранилище невозможно прочитать
     */
    public List<Expense> getAllExpenses() throws IOException {
        return repository.loadAll().stream()
                .sorted(Comparator.comparing(Expense::date).reversed()
                        .thenComparing(Expense::id))
                .toList();
    }

    /**
     * Возвращает расходы выбранной категории.
     *
     * @param category название категории
     * @return список расходов выбранной категории
     * @throws IOException если хранилище невозможно прочитать
     */
    public List<Expense> getExpensesByCategory(String category) throws IOException {
        validateCategory(category);
        return repository.loadAll().stream()
                .filter(expense -> expense.category().equals(category))
                .sorted(Comparator.comparing(Expense::date).reversed())
                .toList();
    }

    /**
     * Вычисляет общую сумму расходов.
     *
     * @return общая сумма с точностью до копеек
     * @throws IOException если хранилище невозможно прочитать
     */
    public BigDecimal getTotalAmount() throws IOException {
        return repository.loadAll().stream()
                .map(Expense::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    /**
     * Формирует статистику по всем категориям, включая категории без расходов.
     *
     * @return список статистических показателей по категориям
     * @throws IOException если хранилище невозможно прочитать
     */
    public List<CategoryStatistics> getCategoryStatistics() throws IOException {
        List<Expense> expenses = repository.loadAll();

        BigDecimal total = expenses.stream()
                .map(Expense::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        Map<String, List<Expense>> groupedExpenses = expenses.stream()
                .collect(Collectors.groupingBy(Expense::category));

        return ExpenseCategory.titles().stream()
                .map(category -> createCategoryStatistics(category, groupedExpenses.get(category), total))
                .toList();
    }

    /**
     * Возвращает статистику только для выбранной категории.
     *
     * @param category название категории
     * @return статистика категории
     * @throws IOException если хранилище невозможно прочитать
     */
    public CategoryStatistics getCategoryStatistics(String category) throws IOException {
        validateCategory(category);
        return getCategoryStatistics().stream()
                .filter(statistics -> statistics.category().equals(category))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Категория не найдена: " + category));
    }

    /**
     * Проверяет сумму, категорию и дату перед добавлением записи.
     * @param amount сумма расхода
     * @param category категория расхода
     * @param date дата расхода
     */
    private void validateExpenseInput(BigDecimal amount, String category, LocalDate date) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Сумма должна быть положительным числом.");
        }
        validateCategory(category);
        if (date == null) {
            throw new IllegalArgumentException("Необходимо указать дату расхода.");
        }
    }

    /** Проверяет наличие категории в предустановленном справочнике.
     * @param category название категории
     */
    private void validateCategory(String category) {
        if (!ExpenseCategory.containsTitle(category)) {
            throw new IllegalArgumentException("Выберите категорию из предложенного списка.");
        }
    }

    /** Рассчитывает сумму, количество записей и долю категории.
     * @param category название категории
     * @param categoryExpenses расходы категории или null, если записей нет
     * @param total общая сумма расходов
     * @return рассчитанная статистика категории
     */
    private CategoryStatistics createCategoryStatistics(
            String category,
            List<Expense> categoryExpenses,
            BigDecimal total
    ) {
        List<Expense> safeExpenses = categoryExpenses == null ? List.of() : categoryExpenses;
        BigDecimal categoryTotal = safeExpenses.stream()
                .map(Expense::amount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal percentage = total.compareTo(BigDecimal.ZERO) == 0
                ? BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)
                : categoryTotal.multiply(HUNDRED).divide(total, 2, RoundingMode.HALF_UP);

        return new CategoryStatistics(category, categoryTotal.setScale(2, RoundingMode.HALF_UP),
                safeExpenses.size(), percentage);
    }
}
