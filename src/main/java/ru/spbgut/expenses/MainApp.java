package ru.spbgut.expenses;

import javafx.application.Application;
import javafx.beans.property.SimpleLongProperty;
import javafx.beans.property.SimpleStringProperty;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.chart.PieChart;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.FileChooser;
import javafx.stage.Stage;
import javafx.util.converter.LocalDateStringConverter;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import ru.spbgut.expenses.export.ExcelExportService;
import ru.spbgut.expenses.model.CategoryStatistics;
import ru.spbgut.expenses.model.Expense;
import ru.spbgut.expenses.model.ExpenseCategory;
import ru.spbgut.expenses.repository.CsvExpenseRepository;
import ru.spbgut.expenses.service.ExpenseService;
import ru.spbgut.expenses.util.AppPaths;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Главное окно приложения учёта личных расходов.
 */
public class MainApp extends Application {

    private static final Logger LOGGER = LogManager.getLogger(MainApp.class);
    private static final String ALL_CATEGORIES = "Все категории";
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("dd.MM.yyyy");

    private ExpenseService expenseService;
    private ExcelExportService excelExportService;

    private final ObservableList<Expense> expenseRows = FXCollections.observableArrayList();
    private final ObservableList<CategoryStatistics> statisticsRows = FXCollections.observableArrayList();
    private List<CategoryStatistics> allStatistics = List.of();

    private TableView<Expense> expenseTable;
    private TableView<CategoryStatistics> statisticsTable;
    private ComboBox<String> inputCategory;
    private ComboBox<String> filterCategory;
    private TextField amountField;
    private DatePicker datePicker;
    private TextArea descriptionArea;
    private Label totalLabel;
    private Label countLabel;
    private PieChart pieChart;

    /**
     * Создаёт главное окно, подключает сервисы и загружает сохранённые расходы.
     *
     * @param stage главное окно JavaFX
     */
    @Override
    public void start(Stage stage) {
        CsvExpenseRepository repository = new CsvExpenseRepository(AppPaths.expensesFile());
        expenseService = new ExpenseService(repository);
        excelExportService = new ExcelExportService();

        BorderPane root = new BorderPane();
        root.getStyleClass().add("app-root");
        root.setTop(createHeader());
        root.setCenter(createMainContent(stage));
        root.setPadding(new Insets(18));

        Scene scene = new Scene(root, 1180, 760);
        scene.getStylesheets().add(getClass().getResource("/app.css").toExternalForm());

        stage.setTitle("Личные траты — учёт расходов");
        stage.setMinWidth(980);
        stage.setMinHeight(680);
        stage.setScene(scene);
        stage.show();

        refreshData();
        LOGGER.info("Приложение запущено. Файл данных: {}", repository.getFilePath());
    }

    /** Создаёт верхнюю панель с названием приложения и общей суммой расходов.
     * @return верхняя панель интерфейса
     */
    private VBox createHeader() {
        Label title = new Label("Личные траты");
        title.getStyleClass().add("page-title");

        Label subtitle = new Label("Учёт расходов по датам и категориям");
        subtitle.getStyleClass().add("page-subtitle");

        VBox titleBox = new VBox(4, title, subtitle);

        totalLabel = new Label("0,00 ₽");
        totalLabel.getStyleClass().add("total-value");

        Label totalCaption = new Label("Всего потрачено");
        totalCaption.getStyleClass().add("muted-label");

        VBox totalBox = new VBox(3, totalCaption, totalLabel);
        totalBox.setAlignment(Pos.CENTER_RIGHT);

        countLabel = new Label("Записей: 0");
        countLabel.getStyleClass().add("muted-label");

        VBox rightBox = new VBox(4, totalBox, countLabel);
        rightBox.setAlignment(Pos.CENTER_RIGHT);

        HBox header = new HBox(titleBox, new Region(), rightBox);
        HBox.setHgrow(header.getChildren().get(1), Priority.ALWAYS);
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(0, 0, 18, 0));

        return new VBox(header, new Separator());
    }

    /** Формирует основную область окна из формы, статистики и таблицы расходов.
     * @param stage главное окно для диалогов выбора файла
     * @return корневой узел основной области
     */
    private Node createMainContent(Stage stage) {
        VBox inputPanel = createInputPanel();
        VBox overviewPanel = createOverviewPanel();
        VBox expensesPanel = createExpensesPanel(stage);

        VBox rightColumn = new VBox(14, overviewPanel, expensesPanel);
        VBox.setVgrow(expensesPanel, Priority.ALWAYS);

        HBox content = new HBox(16, inputPanel, rightColumn);
        inputPanel.setPrefWidth(290);
        inputPanel.setMinWidth(260);
        HBox.setHgrow(rightColumn, Priority.ALWAYS);
        return content;
    }

    /** Создаёт форму ввода нового расхода.
     * @return панель ввода данных
     */
    private VBox createInputPanel() {
        Label panelTitle = new Label("Новый расход");
        panelTitle.getStyleClass().add("section-title");

        amountField = new TextField();
        amountField.setPromptText("Например, 1250,50");

        inputCategory = new ComboBox<>(FXCollections.observableArrayList(ExpenseCategory.titles()));
        inputCategory.setPromptText("Выберите категорию");
        inputCategory.setMaxWidth(Double.MAX_VALUE);

        datePicker = new DatePicker(LocalDate.now());
        datePicker.setEditable(false);
        datePicker.setConverter(new LocalDateStringConverter(DATE_FORMAT, DATE_FORMAT));
        datePicker.setMaxWidth(Double.MAX_VALUE);

        descriptionArea = new TextArea();
        descriptionArea.setPromptText("Комментарий (необязательно)");
        descriptionArea.setPrefRowCount(3);
        descriptionArea.setWrapText(true);

        Button addButton = new Button("Добавить расход");
        addButton.getStyleClass().add("primary-button");
        addButton.setMaxWidth(Double.MAX_VALUE);
        addButton.setOnAction(event -> addExpense());

        Label hint = new Label("Доступно категорий: " + ExpenseCategory.values().length);
        hint.getStyleClass().add("muted-label");

        VBox panel = new VBox(10,
                panelTitle,
                fieldLabel("Сумма, руб."),
                amountField,
                fieldLabel("Категория"),
                inputCategory,
                fieldLabel("Дата расхода"),
                datePicker,
                fieldLabel("Описание"),
                descriptionArea,
                addButton,
                new Separator(),
                hint
        );
        panel.getStyleClass().add("surface-panel");
        panel.setPadding(new Insets(16));
        return panel;
    }

    /** Создаёт таблицу статистики и круговую диаграмму распределения расходов.
     * @return панель статистики
     */
    private VBox createOverviewPanel() {
        Label title = new Label("Статистика по категориям");
        title.getStyleClass().add("section-title");

        statisticsTable = new TableView<>(statisticsRows);
        statisticsTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        statisticsTable.setPrefHeight(205);
        statisticsTable.setPlaceholder(new Label("Пока нет расходов"));

        TableColumn<CategoryStatistics, String> categoryColumn = new TableColumn<>("Категория");
        categoryColumn.setMinWidth(165);
        categoryColumn.setCellValueFactory(data ->
                new SimpleStringProperty(data.getValue().category()));

        TableColumn<CategoryStatistics, String> amountColumn = new TableColumn<>("Сумма");
        amountColumn.setCellValueFactory(data ->
                new SimpleStringProperty(formatMoney(data.getValue().totalAmount())));

        TableColumn<CategoryStatistics, String> percentageColumn = new TableColumn<>("Доля");
        percentageColumn.setCellValueFactory(data ->
                new SimpleStringProperty(data.getValue().percentage().toPlainString().replace('.', ',') + " %"));

        TableColumn<CategoryStatistics, Number> countColumn = new TableColumn<>("Записей");
        countColumn.setCellValueFactory(data ->
                new SimpleLongProperty(data.getValue().expenseCount()));

        statisticsTable.getColumns().setAll(List.of(categoryColumn, amountColumn, percentageColumn, countColumn));

        pieChart = new PieChart();
        pieChart.setAnimated(false);
        pieChart.setTitle("Распределение расходов");
        pieChart.setLegendVisible(true);
        pieChart.setLabelsVisible(false);
        pieChart.setPrefHeight(240);

        HBox content = new HBox(12, statisticsTable, pieChart);
        HBox.setHgrow(statisticsTable, Priority.ALWAYS);
        HBox.setHgrow(pieChart, Priority.ALWAYS);
        statisticsTable.setPrefWidth(510);
        pieChart.setPrefWidth(360);

        VBox panel = new VBox(10, title, content);
        panel.getStyleClass().add("surface-panel");
        panel.setPadding(new Insets(16));
        return panel;
    }

    /** Создаёт таблицу расходов, фильтр категорий и кнопки экспорта.
     * @param stage главное окно для диалога сохранения
     * @return панель списка расходов
     */
    private VBox createExpensesPanel(Stage stage) {
        Label title = new Label("Список расходов");
        title.getStyleClass().add("section-title");

        filterCategory = new ComboBox<>();
        filterCategory.getItems().add(ALL_CATEGORIES);
        filterCategory.getItems().addAll(ExpenseCategory.titles());
        filterCategory.setValue(ALL_CATEGORIES);
        filterCategory.setOnAction(event -> refreshExpenseTable());

        Button exportAllButton = new Button("Экспорт всех в Excel");
        exportAllButton.setOnAction(event -> exportAll(stage));

        Button exportCategoryButton = new Button("Экспорт категории");
        exportCategoryButton.setOnAction(event -> exportSelectedCategory(stage));

        HBox filters = new HBox(8,
                new Label("Показать:"),
                filterCategory,
                new Region(),
                exportAllButton,
                exportCategoryButton
        );
        HBox.setHgrow(filters.getChildren().get(2), Priority.ALWAYS);
        filters.setAlignment(Pos.CENTER_LEFT);

        expenseTable = new TableView<>(expenseRows);
        expenseTable.setColumnResizePolicy(TableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        expenseTable.setPlaceholder(new Label("Добавьте первый расход"));

        TableColumn<Expense, String> dateColumn = new TableColumn<>("Дата");
        dateColumn.setCellValueFactory(data ->
                new SimpleStringProperty(data.getValue().date().format(DATE_FORMAT)));

        TableColumn<Expense, String> categoryColumn = new TableColumn<>("Категория");
        categoryColumn.setCellValueFactory(data ->
                new SimpleStringProperty(data.getValue().category()));

        TableColumn<Expense, String> amountColumn = new TableColumn<>("Сумма");
        amountColumn.setCellValueFactory(data ->
                new SimpleStringProperty(formatMoney(data.getValue().amount())));

        TableColumn<Expense, String> descriptionColumn = new TableColumn<>("Описание");
        descriptionColumn.setCellValueFactory(data ->
                new SimpleStringProperty(data.getValue().description()));

        expenseTable.getColumns().setAll(List.of(dateColumn, categoryColumn, amountColumn, descriptionColumn));
        VBox.setVgrow(expenseTable, Priority.ALWAYS);

        VBox panel = new VBox(10, title, filters, expenseTable);
        panel.getStyleClass().add("surface-panel");
        panel.setPadding(new Insets(16));
        return panel;
    }

    /** Создаёт подпись поля формы с единым стилем.
     * @param value текст подписи
     * @return оформленная подпись
     */
    private Label fieldLabel(String value) {
        Label label = new Label(value);
        label.getStyleClass().add("field-label");
        return label;
    }

    /** Проверяет значения формы и передаёт корректный расход сервису.
     */
    private void addExpense() {
        try {
            String amountText = amountField.getText().trim().replace(',', '.');
            if (!amountText.matches("[+-]?[0-9]{1,12}(\\.[0-9]{1,2})?")) {
                throw new NumberFormatException("Недопустимый формат суммы.");
            }
            BigDecimal amount = new BigDecimal(amountText);
            String category = inputCategory.getValue();
            LocalDate date = datePicker.getValue();

            expenseService.addExpense(amount, category, date, descriptionArea.getText());
            amountField.clear();
            descriptionArea.clear();
            inputCategory.getSelectionModel().clearSelection();
            datePicker.setValue(LocalDate.now());

            refreshData();
            showInformation("Расход успешно добавлен.");
        } catch (NumberFormatException exception) {
            showError("Введите сумму: до 12 цифр и не более двух знаков после запятой (например, 1250,50).");
        } catch (IllegalArgumentException exception) {
            showError(exception.getMessage());
        } catch (IOException exception) {
            LOGGER.error("Не удалось сохранить расход", exception);
            showError("Не удалось сохранить расход. Проверьте доступ к файлу данных.");
        }
    }

    /** Перечитывает расходы и обновляет общую статистику интерфейса.
     */
    private void refreshData() {
        try {
            List<Expense> allExpenses = expenseService.getAllExpenses();
            expenseRows.setAll(allExpenses);
            allStatistics = expenseService.getCategoryStatistics();
            totalLabel.setText(formatMoney(expenseService.getTotalAmount()));
            countLabel.setText("Записей: " + allExpenses.size());
            refreshExpenseTable();
        } catch (IOException exception) {
            LOGGER.error("Ошибка загрузки данных", exception);
            showError("Не удалось загрузить сохранённые расходы. Проверьте файл данных.");
        }
    }

    /** Применяет выбранную категорию к таблице расходов и статистике.
     */
    private void refreshExpenseTable() {
        if (expenseTable == null || filterCategory == null) {
            return;
        }

        String selectedCategory = filterCategory.getValue();
        if (selectedCategory == null || ALL_CATEGORIES.equals(selectedCategory)) {
            expenseTable.setItems(FXCollections.observableArrayList(expenseRows));
            statisticsRows.setAll(allStatistics);
        } else {
            expenseTable.setItems(FXCollections.observableArrayList(
                    expenseRows.stream()
                            .filter(expense -> expense.category().equals(selectedCategory))
                            .toList()
            ));
            statisticsRows.setAll(allStatistics.stream()
                    .filter(item -> item.category().equals(selectedCategory))
                    .toList());
        }
        updatePieChart(statisticsRows);
    }

    /** Перестраивает диаграмму по переданным статистическим данным.
     * @param statistics список статистики категорий
     */
    private void updatePieChart(List<CategoryStatistics> statistics) {
        List<PieChart.Data> chartData = statistics.stream()
                .filter(item -> item.totalAmount().compareTo(BigDecimal.ZERO) > 0)
                .map(item -> new PieChart.Data(item.category(), item.totalAmount().doubleValue()))
                .toList();
        pieChart.setData(FXCollections.observableArrayList(chartData));
    }

    /** Экспортирует все расходы и общую статистику в XLSX-файл.
     * @param stage главное окно для выбора места сохранения
     */
    private void exportAll(Stage stage) {
        Path destination = chooseExcelFile(stage, "Все_расходы.xlsx");
        if (destination == null) {
            return;
        }

        try {
            excelExportService.exportAll(
                    expenseService.getAllExpenses(),
                    expenseService.getCategoryStatistics(),
                    destination
            );
            showInformation("Файл Excel сохранён:\n" + destination);
        } catch (IOException exception) {
            LOGGER.error("Ошибка экспорта всех расходов", exception);
            showError("Не удалось создать Excel-файл. Проверьте путь и права доступа.");
        }
    }

    /** Экспортирует расходы текущей выбранной категории в XLSX-файл.
     * @param stage главное окно для выбора места сохранения
     */
    private void exportSelectedCategory(Stage stage) {
        String category = filterCategory.getValue();
        if (category == null || ALL_CATEGORIES.equals(category)) {
            showError("Сначала выберите конкретную категорию в списке фильтра.");
            return;
        }

        Path destination = chooseExcelFile(stage, "Расходы_" + safeFileName(category) + ".xlsx");
        if (destination == null) {
            return;
        }

        try {
            excelExportService.exportCategory(
                    category,
                    expenseService.getExpensesByCategory(category),
                    expenseService.getCategoryStatistics(category),
                    destination
            );
            showInformation("Файл Excel сохранён:\n" + destination);
        } catch (IOException exception) {
            LOGGER.error("Ошибка экспорта категории {}", category, exception);
            showError("Не удалось создать Excel-файл. Проверьте путь и права доступа.");
        }
    }

    /** Показывает диалог выбора пути для Excel-файла.
     * @param stage главное окно приложения
     * @param defaultName предлагаемое имя файла
     * @return выбранный путь или null при отмене
     */
    private Path chooseExcelFile(Stage stage, String defaultName) {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Сохранить отчёт Excel");
        chooser.setInitialFileName(defaultName);
        chooser.getExtensionFilters().add(
                new FileChooser.ExtensionFilter("Книга Excel (*.xlsx)", "*.xlsx")
        );
        java.io.File file = chooser.showSaveDialog(stage);
        if (file == null) {
            return null;
        }

        Path path = file.toPath();
        if (!path.toString().toLowerCase().endsWith(".xlsx")) {
            path = Path.of(path + ".xlsx");
        }
        return path;
    }

    /** Удаляет символы, запрещённые в имени файла.
     * @param value исходная строка
     * @return безопасная часть имени файла
     */
    private String safeFileName(String value) {
        return value.replaceAll("[\\\\/:*?\"<>|]", "_").replace(' ', '_');
    }

    /** Форматирует сумму для отображения в интерфейсе.
     * @param amount денежная сумма
     * @return строка с двумя знаками после запятой и символом рубля
     */
    private String formatMoney(BigDecimal amount) {
        return String.format(java.util.Locale.forLanguageTag("ru-RU"), "%,.2f ₽", amount);
    }

    /** Показывает информационное сообщение пользователю.
     * @param message текст сообщения
     */
    private void showInformation(String message) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION);
        alert.setTitle("Личные траты");
        alert.setHeaderText(null);
        alert.setContentText(message);
        alert.showAndWait();
    }

    /** Показывает сообщение об ошибке без аварийного завершения приложения.
     * @param message текст ошибки
     */
    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR);
        alert.setTitle("Ошибка");
        alert.setHeaderText("Операция не выполнена");
        alert.setContentText(message);
        alert.showAndWait();
    }

    /**
     * Записывает завершение работы приложения в журнал.
     */
    @Override
    public void stop() {
        LOGGER.info("Приложение завершает работу.");
    }

    /**
     * Точка входа в приложение.
     *
     * @param args аргументы командной строки
     */
    public static void main(String[] args) {
        launch(args);
    }
}
