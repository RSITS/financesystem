package com.finance.cli;

import com.finance.core.model.Operation;
import com.finance.core.model.OperationType;
import com.finance.core.model.Wallet;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;
import java.util.Map;

final class ReportFormatter {
    private static final DateTimeFormatter DATE_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private ReportFormatter() {
    }

    static String money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    static String report(Wallet wallet) {
        StringBuilder report = new StringBuilder();
        report.append("=== Финансовый отчёт: ").append(wallet.getOwnerLogin()).append(" ===\n");
        report.append("Баланс: ").append(money(wallet.getBalance())).append('\n');
        report.append("Общий доход: ").append(money(wallet.getTotal(OperationType.INCOME))).append('\n');
        appendCategoryTotals(report, "Доходы по категориям",
                wallet.getCategoryTotals(OperationType.INCOME));
        report.append("Общие расходы: ").append(money(wallet.getTotal(OperationType.EXPENSE))).append('\n');
        appendCategoryTotals(report, "Расходы по категориям",
                wallet.getCategoryTotals(OperationType.EXPENSE));
        report.append("Бюджеты:\n");
        if (wallet.getBudgets().isEmpty()) {
            report.append("  Бюджеты не установлены.\n");
        } else {
            report.append(String.format("%-30s %15s %15s %15s%n",
                    "Категория", "Бюджет", "Потрачено", "Остаток"));
            wallet.getBudgets().forEach((category, budget) -> {
                BigDecimal spent = wallet.getExpenses(category);
                report.append(String.format("%-30s %15s %15s %15s%n", category,
                        money(budget), money(spent), money(budget.subtract(spent))));
            });
        }
        return report.toString();
    }

    static String operations(Wallet wallet) {
        if (wallet.getOperations().isEmpty()) {
            return "Операций пока нет.";
        }
        StringBuilder result = new StringBuilder();
        result.append(String.format("%-16s %-8s %-25s %15s  %s%n",
                "Дата", "Тип", "Категория", "Сумма", "Описание"));
        for (Operation operation : wallet.getOperations()) {
            String type = operation.getType() == OperationType.INCOME ? "Доход" : "Расход";
            String description = operation.getDescription().isBlank()
                    ? "-" : operation.getDescription();
            result.append(String.format("%-16s %-8s %-25s %15s  %s%n",
                    DATE_FORMAT.format(operation.getTimestamp()), type, operation.getCategory(),
                    money(operation.getAmount()), description));
        }
        return result.toString().stripTrailing();
    }

    private static void appendCategoryTotals(
            StringBuilder report, String title, Map<String, BigDecimal> totals) {
        report.append(title).append(":\n");
        if (totals.isEmpty()) {
            report.append("  Нет операций.\n");
        } else {
            totals.forEach((category, amount) ->
                    report.append("  ").append(category).append(": ")
                            .append(money(amount)).append('\n'));
        }
    }
}
