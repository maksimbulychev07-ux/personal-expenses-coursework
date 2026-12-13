package ru.spbgut.expenses;

import javafx.application.Application;

/**
 * Отдельная точка входа для запуска JavaFX-приложения из собранного JAR-файла.
 */
public final class Launcher {

    /** Запрещает создание экземпляров класса запуска. */
    private Launcher() {
    }

    /**
     * Запускает главное JavaFX-окно приложения.
     *
     * @param args аргументы командной строки
     */
    public static void main(String[] args) {
        Application.launch(MainApp.class, args);
    }
}
