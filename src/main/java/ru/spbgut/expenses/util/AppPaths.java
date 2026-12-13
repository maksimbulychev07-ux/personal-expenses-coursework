package ru.spbgut.expenses.util;

import java.nio.file.Path;

/**
 * Определяет расположение пользовательских файлов приложения.
 */
public final class AppPaths {

    /**
     * Запрещает создание экземпляров вспомогательного класса.
     */
    private AppPaths() {
    }

    /**
     * Возвращает путь к файлу с сохранёнными расходами.
     *
     * @return абсолютный путь к expenses.csv в домашнем каталоге пользователя
     */
    public static Path expensesFile() {
        return Path.of(System.getProperty("user.home"), ".personal-expenses", "expenses.csv");
    }
}
