package com.finance.core.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class WalletTest {
    @Test
    void calculatesBalanceAndTotals() {
        Wallet wallet = walletWithOperations();

        assertEquals(new BigDecimal("1700"), wallet.getBalance());
        assertEquals(new BigDecimal("3000"), wallet.getTotal(OperationType.INCOME));
        assertEquals(new BigDecimal("1300"), wallet.getTotal(OperationType.EXPENSE));
    }

    @Test
    void calculatesTotalForSeveralCategories() {
        Wallet wallet = walletWithOperations();

        BigDecimal result = wallet.getTotal(OperationType.EXPENSE, List.of("Еда", "Такси"));

        assertEquals(new BigDecimal("1300"), result);
    }

    @Test
    void groupsOperationsByCategory() {
        Wallet wallet = walletWithOperations();

        Map<String, BigDecimal> incomes = wallet.getCategoryTotals(OperationType.INCOME);

        assertEquals(new BigDecimal("2500"), incomes.get("Зарплата"));
        assertEquals(new BigDecimal("500"), incomes.get("Бонус"));
    }

    private Wallet walletWithOperations() {
        Wallet wallet = new Wallet("alice");
        wallet.addOperation(new Operation(
                OperationType.INCOME, "Зарплата", new BigDecimal("2000"), ""));
        wallet.addOperation(new Operation(
                OperationType.INCOME, "Зарплата", new BigDecimal("500"), ""));
        wallet.addOperation(new Operation(
                OperationType.INCOME, "Бонус", new BigDecimal("500"), ""));
        wallet.addOperation(new Operation(
                OperationType.EXPENSE, "Еда", new BigDecimal("300"), ""));
        wallet.addOperation(new Operation(
                OperationType.EXPENSE, "Еда", new BigDecimal("500"), ""));
        wallet.addOperation(new Operation(
                OperationType.EXPENSE, "Такси", BigDecimal.ZERO, ""));
        wallet.addOperation(new Operation(
                OperationType.EXPENSE, "Такси", new BigDecimal("500"), ""));
        return wallet;
    }
}
