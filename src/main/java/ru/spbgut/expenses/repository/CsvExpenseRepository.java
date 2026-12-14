package ru.spbgut.expenses.repository;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.spbgut.expenses.model.Expense;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Реализация хранилища расходов в CSV-файле.
 *
 * <p>Запись выполняется во временный файл с последующей заменой основного.
 * Это уменьшает вероятность потери данных при прерывании записи.</p>
 */
public class CsvExpenseRepository implements ExpenseRepository {

    private static final Logger LOGGER = LogManager.getLogger(CsvExpenseRepository.class);
    private static final String HEADER = "id;date;amount;category;description";

    private final Path filePath;

    /**
     * Создаёт файловое хранилище.
     *
     * @param filePath путь к CSV-файлу
     */
    public CsvExpenseRepository(Path filePath) {
        if (filePath == null) {
            throw new IllegalArgumentException("Путь к файлу данных не задан.");
        }
        this.filePath = filePath.toAbsolutePath();
    }

    /**
     * Возвращает путь к файлу данных.
     *
     * @return абсолютный путь к CSV-файлу
     */
    public Path getFilePath() {
        return filePath;
    }

    /**
     * Загружает строки файла и преобразует их в объекты Expense.
     *
     * @return список загруженных расходов
     * @throws IOException если файл содержит некорректные данные или недоступен
     */
    @Override
    public List<Expense> loadAll() throws IOException {
        if (Files.notExists(filePath)) {
            LOGGER.info("Файл расходов пока не создан: {}", filePath);
            return new ArrayList<>();
        }

        List<Expense> expenses = new ArrayList<>();

        try (BufferedReader reader = Files.newBufferedReader(filePath, StandardCharsets.UTF_8)) {
            String header = reader.readLine();
            if (header == null) {
                throw new IOException("CSV-файл пустой: отсутствует заголовок " + filePath);
            }
            if (header.startsWith("\uFEFF")) {
                header = header.substring(1);
            }
            if (!HEADER.equals(header)) {
                throw new IOException("Некорректный заголовок CSV-файла " + filePath
                        + ". Ожидалось: " + HEADER);
            }

            String line;
            int lineNumber = 1;

            while ((line = reader.readLine()) != null) {
                lineNumber++;
                if (line.isBlank()) {
                    continue;
                }

                try {
                    List<String> fields = parseCsvLine(line);
                    if (fields.size() != 5) {
                        throw new IllegalArgumentException("Ожидалось 5 полей, получено: " + fields.size());
                    }

                    Expense expense = new Expense(
                            UUID.fromString(fields.get(0)),
                            LocalDate.parse(fields.get(1)),
                            new BigDecimal(fields.get(2)),
                            fields.get(3),
                            fields.get(4)
                    );
                    expenses.add(expense);
                } catch (RuntimeException exception) {
                    throw new IOException(
                            "Ошибка чтения строки " + lineNumber + " файла " + filePath + ": "
                                    + exception.getMessage(),
                            exception
                    );
                }
            }
        }

        LOGGER.info("Загружено записей о расходах: {}", expenses.size());
        return expenses;
    }

    /**
     * Перезаписывает файл полным актуальным списком расходов.
     *
     * @param expenses список расходов
     * @throws IOException если запись или замена файла не удалась
     */
    @Override
    public void saveAll(List<Expense> expenses) throws IOException {
        if (expenses == null) {
            throw new IllegalArgumentException("Список расходов не должен быть null.");
        }

        Path parent = filePath.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        Path temporaryFile = filePath.resolveSibling(filePath.getFileName() + ".tmp");

        try (BufferedWriter writer = Files.newBufferedWriter(temporaryFile, StandardCharsets.UTF_8)) {
            writer.write(HEADER);
            writer.newLine();

            for (Expense expense : expenses) {
                writer.write(toCsvLine(expense));
                writer.newLine();
            }
        } catch (IOException exception) {
            Files.deleteIfExists(temporaryFile);
            throw exception;
        }

        try {
            try {
                Files.move(
                        temporaryFile,
                        filePath,
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE
                );
            } catch (AtomicMoveNotSupportedException exception) {
                Files.move(temporaryFile, filePath, StandardCopyOption.REPLACE_EXISTING);
            }
        } finally {
            try {
                Files.deleteIfExists(temporaryFile);
            } catch (IOException cleanupException) {
                LOGGER.warn("Не удалось удалить временный файл {}", temporaryFile, cleanupException);
            }
        }

        LOGGER.info("Сохранено записей о расходах: {}", expenses.size());
    }

    /** Преобразует одну запись расхода в строку CSV.
     * @param expense запись расхода
     * @return строка с разделителями и экранированными полями
     */
    private String toCsvLine(Expense expense) {
        return String.join(";",
                escape(expense.id().toString()),
                escape(expense.date().toString()),
                escape(expense.amount().toPlainString()),
                escape(expense.category()),
                escape(expense.description().replace('\n', ' ').replace('\r', ' '))
        );
    }

    /** Экранирует значение CSV-поля по правилам двойных кавычек.
     * @param value исходное значение
     * @return экранированное значение
     */
    private String escape(String value) {
        if (value.contains(";") || value.contains("\"") || value.contains("\n") || value.contains("\r")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    /** Разбирает одну строку CSV с учётом кавычек и разделителей внутри полей.
     * @param line исходная строка
     * @return список значений полей
     */
    private List<String> parseCsvLine(String line) {
        List<String> fields = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        boolean insideQuotes = false;
        boolean afterClosingQuote = false;

        for (int index = 0; index < line.length(); index++) {
            char character = line.charAt(index);

            if (insideQuotes) {
                if (character == '"') {
                    if (index + 1 < line.length() && line.charAt(index + 1) == '"') {
                        current.append('"');
                        index++;
                    } else {
                        insideQuotes = false;
                        afterClosingQuote = true;
                    }
                } else {
                    current.append(character);
                }
                continue;
            }

            if (afterClosingQuote) {
                if (character != ';') {
                    throw new IllegalArgumentException("После закрывающей кавычки ожидался разделитель.");
                }
                fields.add(current.toString());
                current.setLength(0);
                afterClosingQuote = false;
                continue;
            }

            if (character == ';') {
                fields.add(current.toString());
                current.setLength(0);
            } else if (character == '"') {
                if (current.length() != 0) {
                    throw new IllegalArgumentException("Кавычка допустима только в начале CSV-поля.");
                }
                insideQuotes = true;
            } else {
                current.append(character);
            }
        }

        if (insideQuotes) {
            throw new IllegalArgumentException("Не закрыта кавычка в CSV-поле.");
        }

        fields.add(current.toString());
        return fields;
    }
}
