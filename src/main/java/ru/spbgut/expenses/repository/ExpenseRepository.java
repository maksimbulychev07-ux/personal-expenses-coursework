package ru.spbgut.expenses.repository;

import ru.spbgut.expenses.model.Expense;

import java.io.IOException;
import java.util.List;

/**
 * Контракт хранилища расходов.
 */
public interface ExpenseRepository {

    /**
     * Загружает сохранённые расходы.
     *
     * @return список расходов; при отсутствии файла возвращается пустой список
     * @throws IOException если файл невозможно прочитать или разобрать
     */
    List<Expense> loadAll() throws IOException;

    /**
     * Сохраняет полный список расходов.
     *
     * @param expenses список записей для сохранения
     * @throws IOException если данные невозможно записать
     */
    void saveAll(List<Expense> expenses) throws IOException;
}
