package ru.spbgut.expenses.model;

import java.util.Arrays;
import java.util.List;

/**
 * Справочник категорий личных расходов.
 */
public enum ExpenseCategory {
    FOOD("Продукты и питание"),
    TRANSPORT("Транспорт"),
    HOUSING("Жильё"),
    UTILITIES("Коммунальные услуги"),
    HEALTH("Здоровье"),
    SHOPPING("Покупки"),
    ENTERTAINMENT("Развлечения"),
    EDUCATION("Образование"),
    COMMUNICATION("Связь"),
    CLOTHING("Одежда и обувь"),
    TRAVEL("Путешествия"),
    OTHER("Прочее");

    private final String title;

    /**
     * Создаёт значение справочника с отображаемым названием.
     *
     * @param title название категории
     */
    ExpenseCategory(String title) {
        this.title = title;
    }

    /**
     * Возвращает отображаемое название категории.
     *
     * @return название категории на русском языке
     */
    public String getTitle() {
        return title;
    }

    /**
     * Возвращает список названий всех доступных категорий.
     *
     * @return неизменяемый список категорий
     */
    public static List<String> titles() {
        return Arrays.stream(values())
                .map(ExpenseCategory::getTitle)
                .toList();
    }

    /**
     * Проверяет, содержится ли название в справочнике категорий.
     *
     * @param title название для проверки
     * @return true, если категория существует
     */
    public static boolean containsTitle(String title) {
        return Arrays.stream(values())
                .anyMatch(category -> category.title.equals(title));
    }
}
