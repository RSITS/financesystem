package com.finance.cli;

import com.finance.core.model.OperationType;
import com.finance.core.service.AuthService;
import com.finance.core.service.FinanceService;
import com.finance.infra.storage.StorageException;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

public class FinanceCli {
    private final AuthService authService;
    private final FinanceService financeService;
    private String currentLogin;

    public FinanceCli(AuthService authService, FinanceService financeService) {
        this.authService = authService;
        this.financeService = financeService;
    }

    public void run(BufferedReader reader, PrintWriter writer) throws IOException {
        writer.println("Личные финансы. Введите help для справки.");
        boolean running = true;
        while (running) {
            writer.print(currentLogin == null ? "> " : currentLogin + "> ");
            writer.flush();
            String line = reader.readLine();
            if (line == null) {
                saveCurrentWallet();
                break;
            }
            if (line.isBlank()) {
                continue;
            }
            try {
                running = execute(CommandParser.tokenize(line), writer);
            } catch (IllegalArgumentException | StorageException exception) {
                writer.println("Ошибка: " + exception.getMessage());
            }
        }
        writer.flush();
    }

    private boolean execute(List<String> tokens, PrintWriter writer) {
        String command = tokens.get(0).toLowerCase();
        if (command.equals("help")) {
            printHelp(writer);
            return true;
        }
        if (command.equals("exit")) {
            saveCurrentWallet();
            writer.println("Данные сохранены. До свидания!");
            return false;
        }
        if (currentLogin == null) {
            executeLoggedOut(tokens, command, writer);
            return true;
        }
        executeLoggedIn(tokens, command, writer);
        return true;
    }

    private void executeLoggedOut(List<String> tokens, String command, PrintWriter writer) {
        switch (command) {
            case "register" -> {
                requireSize(tokens, 3, "register <логин> <пароль>");
                authService.register(tokens.get(1), tokens.get(2));
                writer.println("Пользователь зарегистрирован. Теперь выполните login.");
            }
            case "login" -> {
                requireSize(tokens, 3, "login <логин> <пароль>");
                currentLogin = authService.authenticate(tokens.get(1), tokens.get(2)).getLogin();
                financeService.loadWallet(currentLogin);
                writer.println("Добро пожаловать, " + currentLogin + "!");
            }
            default -> writer.println("Сначала выполните register или login. Команда help покажет примеры.");
        }
    }

    private void executeLoggedIn(List<String> tokens, String command, PrintWriter writer) {
        switch (command) {
            case "logout" -> {
                requireSize(tokens, 1, "logout");
                saveCurrentWallet();
                writer.println("Кошелёк сохранён. Вы вышли из аккаунта.");
                currentLogin = null;
            }
            case "category" -> handleCategory(tokens, writer);
            case "categories" -> {
                requireSize(tokens, 1, "categories");
                writer.println(financeService.getWallet(currentLogin).getCategories().isEmpty()
                        ? "Категорий пока нет."
                        : String.join(", ", financeService.getWallet(currentLogin).getCategories()));
            }
            case "income" -> handleOperation(tokens, OperationType.INCOME, writer);
            case "expense" -> handleOperation(tokens, OperationType.EXPENSE, writer);
            case "budget" -> handleBudget(tokens, writer);
            case "balance" -> {
                requireSize(tokens, 1, "balance");
                writer.println("Баланс: " + ReportFormatter.money(
                        financeService.getWallet(currentLogin).getBalance()));
            }
            case "operations" -> {
                requireSize(tokens, 1, "operations");
                writer.println(ReportFormatter.operations(financeService.getWallet(currentLogin)));
            }
            case "sum" -> handleSum(tokens, writer);
            case "report" -> handleReport(tokens, writer);
            case "transfer" -> {
                requireSize(tokens, 3, "transfer <логин-получателя> <сумма>");
                List<String> notifications = financeService.transfer(
                        currentLogin, tokens.get(1).toLowerCase(), parseAmount(tokens.get(2)));
                writer.println("Перевод выполнен.");
                printNotifications(notifications, writer);
            }
            case "export" -> {
                requireSize(tokens, 2, "export <путь-к-json>");
                financeService.exportWallet(currentLogin, Path.of(tokens.get(1)));
                writer.println("Снимок кошелька экспортирован.");
            }
            case "import" -> {
                requireSize(tokens, 2, "import <путь-к-json>");
                financeService.importWallet(currentLogin, Path.of(tokens.get(1)));
                writer.println("Снимок кошелька импортирован.");
            }
            default -> writer.println("Неизвестная команда. Введите help для справки.");
        }
    }

    private void handleCategory(List<String> tokens, PrintWriter writer) {
        if (tokens.size() < 2) {
            throw new IllegalArgumentException("Использование: category add|rename|delete ...");
        }
        switch (tokens.get(1)) {
            case "add" -> {
                requireSize(tokens, 3, "category add <название>");
                financeService.addCategory(currentLogin, tokens.get(2));
                writer.println("Категория добавлена.");
            }
            case "rename" -> {
                requireSize(tokens, 4, "category rename <старое> <новое>");
                financeService.renameCategory(currentLogin, tokens.get(2), tokens.get(3));
                writer.println("Категория переименована.");
            }
            case "delete" -> {
                requireSize(tokens, 3, "category delete <название>");
                financeService.deleteCategory(currentLogin, tokens.get(2));
                writer.println("Категория удалена.");
            }
            default -> throw new IllegalArgumentException(
                    "Использование: category add|rename|delete ...");
        }
    }

    private void handleOperation(
            List<String> tokens, OperationType type, PrintWriter writer) {
        requireMinimumSize(tokens, 3, (type == OperationType.INCOME ? "income" : "expense")
                + " <категория> <сумма> [описание]");
        String description = tokens.size() > 3 ? String.join(" ", tokens.subList(3, tokens.size())) : "";
        if (type == OperationType.INCOME) {
            financeService.addIncome(
                    currentLogin, tokens.get(1), parseAmount(tokens.get(2)), description);
            writer.println("Доход добавлен.");
        } else {
            List<String> notifications = financeService.addExpense(
                    currentLogin, tokens.get(1), parseAmount(tokens.get(2)), description);
            writer.println("Расход добавлен.");
            printNotifications(notifications, writer);
        }
    }

    private void handleBudget(List<String> tokens, PrintWriter writer) {
        if (tokens.size() < 2) {
            throw new IllegalArgumentException("Использование: budget set|remove ...");
        }
        if (tokens.get(1).equals("set")) {
            requireSize(tokens, 4, "budget set <категория> <сумма>");
            List<String> notifications = financeService.setBudget(
                    currentLogin, tokens.get(2), parseAmount(tokens.get(3)));
            writer.println("Бюджет сохранён.");
            printNotifications(notifications, writer);
        } else if (tokens.get(1).equals("remove")) {
            requireSize(tokens, 3, "budget remove <категория>");
            financeService.removeBudget(currentLogin, tokens.get(2));
            writer.println("Бюджет удалён.");
        } else {
            throw new IllegalArgumentException("Использование: budget set|remove ...");
        }
    }

    private void handleSum(List<String> tokens, PrintWriter writer) {
        requireMinimumSize(tokens, 2, "sum income|expense [категория1,категория2]");
        OperationType type = switch (tokens.get(1)) {
            case "income" -> OperationType.INCOME;
            case "expense" -> OperationType.EXPENSE;
            default -> throw new IllegalArgumentException("Тип суммы: income или expense.");
        };
        List<String> categories = tokens.size() == 2 ? List.of()
                : Arrays.stream(tokens.get(2).split(",", -1)).map(String::trim).distinct().toList();
        BigDecimal total = financeService.getTotal(currentLogin, type, categories);
        String selection = categories.isEmpty() ? "все категории" : String.join(", ", categories);
        writer.println((type == OperationType.INCOME ? "Доходы" : "Расходы") + " ("
                + selection + "): " + ReportFormatter.money(total));
    }

    private void handleReport(List<String> tokens, PrintWriter writer) {
        requireMinimumSize(tokens, 1, "report [путь-к-файлу]");
        if (tokens.size() > 2) {
            throw new IllegalArgumentException("Использование: report [путь-к-файлу]");
        }
        String report = ReportFormatter.report(financeService.getWallet(currentLogin));
        if (tokens.size() == 1) {
            writer.print(report);
        } else {
            try {
                Path path = Path.of(tokens.get(1));
                Path parent = path.getParent();
                if (parent != null) {
                    Files.createDirectories(parent);
                }
                Files.writeString(path, report, StandardCharsets.UTF_8);
                writer.println("Отчёт сохранён: " + path);
            } catch (IOException exception) {
                throw new IllegalArgumentException("Не удалось сохранить отчёт: "
                        + exception.getMessage());
            }
        }
    }

    private void saveCurrentWallet() {
        if (currentLogin != null) {
            financeService.saveAndUnload(currentLogin);
        }
    }

    private BigDecimal parseAmount(String value) {
        try {
            return new BigDecimal(value.replace(',', '.'));
        } catch (NumberFormatException exception) {
            throw new IllegalArgumentException("Некорректная сумма. Пример: 1500 или 99.90");
        }
    }

    private void requireSize(List<String> tokens, int expected, String usage) {
        if (tokens.size() != expected) {
            throw new IllegalArgumentException("Использование: " + usage);
        }
    }

    private void requireMinimumSize(List<String> tokens, int minimum, String usage) {
        if (tokens.size() < minimum) {
            throw new IllegalArgumentException("Использование: " + usage);
        }
    }

    private void printNotifications(List<String> notifications, PrintWriter writer) {
        notifications.forEach(notification -> writer.println("! " + notification));
    }

    private void printHelp(PrintWriter writer) {
        writer.println("""
                До входа:
                  register <логин> <пароль>       регистрация
                  login <логин> <пароль>          вход и загрузка кошелька
                После входа:
                  category add <название>         создать категорию
                  category rename <старое> <новое> переименовать категорию
                  category delete <название>      удалить неиспользуемую категорию
                  categories                      список категорий
                  income <категория> <сумма> [описание]
                  expense <категория> <сумма> [описание]
                  budget set <категория> <сумма>  установить или изменить бюджет
                  budget remove <категория>       удалить бюджет
                  balance                         текущий баланс
                  operations                      все операции
                  sum income|expense [категории-через-запятую]
                  report [путь]                   отчёт в терминал или файл
                  transfer <логин> <сумма>        перевод другому пользователю
                  export <путь> / import <путь>   экспорт/импорт JSON-снимка
                  logout                          сохранить и выйти из аккаунта
                Общие: help, exit (сохранить и завершить).
                Названия с пробелами заключайте в кавычки: expense "Коммунальные услуги" 3000
                """);
    }
}
