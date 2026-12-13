package ru.spbgut.expenses.model;

import java.math.BigDecimal;

/**
 * Сводная статистика по одной категории расходов.
 *
 * @param category название категории
 * @param totalAmount сумма расходов в категории
 * @param expenseCount количество записей
 * @param percentage доля категории от общей суммы расходов, в процентах
 */
public record CategoryStatistics(
        String category,
        BigDecimal totalAmount,
        long expenseCount,
        BigDecimal percentage
) {
}
