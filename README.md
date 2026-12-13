# Личные траты — курсовая работа, тема №11

Настольное приложение для регистрации личных расходов, расчёта статистики и экспорта данных в Excel.

## Технологии
- Java 21, JavaFX 21.0.2
- Apache POI 5.2.5 (формат XLSX)
- Gradle 8.7
- Log4j 2.24.3
- JUnit Jupiter 5.10.2

## Исходный код
Файл `personal-expenses-code.tar.gz` содержит `build.gradle`, `settings.gradle`, исходники приложения, тесты, ресурсы и исходные тексты UML-диаграмм. Распакуйте архив в отдельную папку перед сборкой.

## Сборка и запуск
Требуется JDK 21 и Gradle 8.7. В папке с распакованным проектом выполните:

```powershell
gradle clean test
gradle build
gradle javadoc
gradle run
```

Собранный объединённый JAR находится в `build/libs/` и имеет суффикс `-all.jar`. Пользовательские данные сохраняются в `%USERPROFILE%\.personal-expenses\expenses.csv`.

## Проверка
GitHub Actions автоматически выполняет тесты JUnit, сборку Windows JAR и генерацию JavaDoc при каждом push в `main`.
