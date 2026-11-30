package com.finance.core.service;

import com.finance.core.model.Wallet;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;

public class NotificationService {
    private static final BigDecimal WARNING_THRESHOLD = new BigDecimal("0.80");

    public List<String> afterExpense(Wallet wallet, String category) {
        List<String> notifications = checkBudget(wallet, category);
        notifications.addAll(checkGeneralLimits(wallet));
        return notifications;
    }

    public List<String> checkBudget(Wallet wallet, String category) {
        List<String> notifications = new ArrayList<>();
        BigDecimal budget = wallet.getBudgets().get(category);
        if (budget == null) {
            return notifications;
        }
        BigDecimal spent = wallet.getExpenses(category);
        if (spent.compareTo(budget) > 0) {
            notifications.add("Превышен бюджет категории «" + category + "» на "
                    + money(spent.subtract(budget)) + ".");
        } else if (spent.compareTo(budget) == 0) {
            notifications.add("Бюджет категории «" + category + "» полностью израсходован.");
        } else if (spent.compareTo(budget.multiply(WARNING_THRESHOLD)) >= 0) {
            notifications.add("Израсходовано 80% или более бюджета категории «" + category + "».");
        }
        return notifications;
    }

    public List<String> checkGeneralLimits(Wallet wallet) {
        List<String> notifications = new ArrayList<>();
        if (wallet.getBalance().compareTo(BigDecimal.ZERO) == 0
                && !wallet.getOperations().isEmpty()) {
            notifications.add("Баланс кошелька равен нулю.");
        }
        if (wallet.getTotal(com.finance.core.model.OperationType.EXPENSE)
                .compareTo(wallet.getTotal(com.finance.core.model.OperationType.INCOME)) > 0) {
            notifications.add("Общие расходы превысили доходы.");
        }
        return notifications;
    }

    private String money(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
