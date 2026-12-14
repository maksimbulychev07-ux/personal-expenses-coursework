package ru.spbgut.expenses.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Objects;
import java.util.UUID;

/**
 * Расход пользователя.
 *
 * @param id уникальный идентификатор записи
 * @param date дата совершения расхода
 * @param amount сумма расхода в рублях
 * @param category категория расхода
 * @param description дополнительное описание
 */
public record Expense(
        UUID id,
        LocalDate date,
        BigDecimal amount,
        String category,
        String description
) {
    /**
     * Проверяет обязательные поля и нормализует сумму, категорию и описание.
     */
    public Expense {
        id = id == null ? UUID.randomUUID() : id;
        Objects.requireNonNull(date, "Дата расхода не должна быть пустой.");
        Objects.requireNonNull(amount, "Сумма расхода не должна быть пустой.");

        if (amount.compareTo(new BigDecimal("0.005")) < 0
                || amount.compareTo(new BigDecimal("999999999999.99")) > 0) {
            throw new IllegalArgumentException("Сумма расхода должна быть от 0,01 до 999 999 999 999,99 руб.");
        }
        amount = amount.setScale(2, RoundingMode.HALF_UP);
        category = category == null ? "" : category.trim();

        if (category.isBlank()) {
            throw new IllegalArgumentException("Необходимо выбрать категорию расхода.");
        }
        if (!ExpenseCategory.containsTitle(category)) {
            throw new IllegalArgumentException("Категория отсутствует в справочнике расходов: " + category);
        }

        description = description == null ? "" : description.trim();
    }
}
