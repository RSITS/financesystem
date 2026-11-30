package com.finance.core.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.finance.core.model.OperationType;
import com.finance.core.model.User;
import com.finance.core.model.Wallet;
import com.finance.testing.InMemoryUserRepository;
import com.finance.testing.InMemoryWalletRepository;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class FinanceServiceTest {
    private FinanceService financeService;
    private InMemoryWalletRepository walletRepository;

    @BeforeEach
    void setUp() {
        InMemoryUserRepository userRepository = new InMemoryUserRepository();
        userRepository.save(new User("alice", "hash"));
        userRepository.save(new User("bob", "hash"));
        walletRepository = new InMemoryWalletRepository();
        financeService = new FinanceService(
                walletRepository, userRepository, new NotificationService());
    }

    @Test
    void createsWalletForUser() {
        Wallet wallet = financeService.loadWallet("alice");

        assertEquals("alice", wallet.getOwnerLogin());
        assertEquals(BigDecimal.ZERO, wallet.getBalance());
    }

    @Test
    void addsIncomeAndExpense() {
        financeService.addCategory("alice", "Зарплата");
        financeService.addCategory("alice", "Еда");

        financeService.addIncome("alice", "Зарплата", new BigDecimal("2000"), "месяц");
        financeService.addExpense("alice", "Еда", new BigDecimal("300"), "магазин");

        Wallet wallet = financeService.getWallet("alice");
        assertEquals(new BigDecimal("1700"), wallet.getBalance());
        assertEquals(2, wallet.getOperations().size());
    }

    @Test
    void rejectsUnknownCategoryAndInvalidAmount() {
        assertThrows(IllegalArgumentException.class,
                () -> financeService.addIncome("alice", "Нет", BigDecimal.TEN, ""));
        financeService.addCategory("alice", "Еда");
        assertThrows(IllegalArgumentException.class,
                () -> financeService.addExpense("alice", "Еда", BigDecimal.ZERO, ""));
    }

    @Test
    void renamesCategoryWithOperationsAndBudget() {
        financeService.addCategory("alice", "Еда");
        financeService.addExpense("alice", "Еда", new BigDecimal("100"), "");
        financeService.setBudget("alice", "Еда", new BigDecimal("500"));

        financeService.renameCategory("alice", "Еда", "Продукты");

        Wallet wallet = financeService.getWallet("alice");
        assertTrue(wallet.getCategories().contains("Продукты"));
        assertFalse(wallet.getCategories().contains("Еда"));
        assertEquals("Продукты", wallet.getOperations().get(0).getCategory());
        assertEquals(new BigDecimal("500"), wallet.getBudgets().get("Продукты"));
    }

    @Test
    void deletesOnlyUnusedCategory() {
        financeService.addCategory("alice", "Временная");
        financeService.deleteCategory("alice", "Временная");
        assertFalse(financeService.getWallet("alice").getCategories().contains("Временная"));

        financeService.addCategory("alice", "Еда");
        financeService.addExpense("alice", "Еда", BigDecimal.TEN, "");
        assertThrows(IllegalArgumentException.class,
                () -> financeService.deleteCategory("alice", "Еда"));
    }

    @Test
    void editsAndRemovesBudget() {
        financeService.addCategory("alice", "Еда");
        financeService.setBudget("alice", "Еда", new BigDecimal("1000"));
        financeService.setBudget("alice", "Еда", new BigDecimal("1200"));
        assertEquals(new BigDecimal("1200"),
                financeService.getWallet("alice").getBudgets().get("Еда"));

        financeService.removeBudget("alice", "Еда");
        assertFalse(financeService.getWallet("alice").getBudgets().containsKey("Еда"));
    }

    @Test
    void calculatesTotalsForSelectedCategories() {
        financeService.addCategory("alice", "Еда");
        financeService.addCategory("alice", "Такси");
        financeService.addCategory("alice", "Дом");
        financeService.addExpense("alice", "Еда", new BigDecimal("100"), "");
        financeService.addExpense("alice", "Такси", new BigDecimal("200"), "");
        financeService.addExpense("alice", "Дом", new BigDecimal("300"), "");

        assertEquals(new BigDecimal("300"), financeService.getTotal(
                "alice", OperationType.EXPENSE, List.of("Еда", "Такси")));
        IllegalArgumentException error = assertThrows(IllegalArgumentException.class,
                () -> financeService.getTotal(
                        "alice", OperationType.EXPENSE, List.of("Еда", "Неизвестная")));
        assertTrue(error.getMessage().contains("Неизвестная"));
    }

    @Test
    void notifiesAtEightyPercentAndAfterOverspending() {
        financeService.addCategory("alice", "Еда");
        financeService.setBudget("alice", "Еда", new BigDecimal("1000"));
        financeService.addIncome("alice", "Еда", new BigDecimal("2000"), "");

        assertTrue(financeService.addExpense("alice", "Еда", new BigDecimal("800"), "")
                .stream().anyMatch(message -> message.contains("80%")));
        assertTrue(financeService.addExpense("alice", "Еда", new BigDecimal("300"), "")
                .stream().anyMatch(message -> message.contains("Превышен")));
    }

    @Test
    void notifiesWhenExpensesExceedIncomeAndBalanceIsZero() {
        financeService.addCategory("alice", "Еда");

        assertTrue(financeService.addExpense("alice", "Еда", new BigDecimal("100"), "")
                .stream().anyMatch(message -> message.contains("превысили доходы")));
        financeService.addIncome("alice", "Еда", new BigDecimal("100"), "");
        assertTrue(financeService.addExpense("alice", "Еда", BigDecimal.TEN, "")
                .stream().anyMatch(message -> message.contains("превысили доходы")));
        financeService.addIncome("alice", "Еда", new BigDecimal("120"), "");
        assertTrue(financeService.addExpense("alice", "Еда", new BigDecimal("110"), "")
                .stream().anyMatch(message -> message.contains("равен нулю")));
    }

    @Test
    void transfersBetweenWallets() {
        financeService.addCategory("alice", "Зарплата");
        financeService.addIncome("alice", "Зарплата", new BigDecimal("1000"), "");

        financeService.transfer("alice", "bob", new BigDecimal("250"));

        assertEquals(new BigDecimal("750"), financeService.getWallet("alice").getBalance());
        assertEquals(new BigDecimal("250"), financeService.getWallet("bob").getBalance());
        assertEquals(new BigDecimal("250"), walletRepository.load("bob").orElseThrow().getBalance());
        assertEquals(OperationType.EXPENSE,
                financeService.getWallet("alice").getOperations().get(1).getType());
        assertEquals(OperationType.INCOME,
                financeService.getWallet("bob").getOperations().get(0).getType());
    }

    @Test
    void validatesTransfer() {
        assertThrows(IllegalArgumentException.class,
                () -> financeService.transfer("alice", "unknown", BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class,
                () -> financeService.transfer("alice", "alice", BigDecimal.TEN));
        assertThrows(IllegalArgumentException.class,
                () -> financeService.transfer("alice", "bob", BigDecimal.TEN));
    }

    @Test
    void exportsAndImportsSnapshot() {
        Path path = Path.of("snapshot.json");
        financeService.addCategory("alice", "Еда");
        financeService.addExpense("alice", "Еда", new BigDecimal("100"), "");
        financeService.exportWallet("alice", path);
        financeService.addExpense("alice", "Еда", new BigDecimal("50"), "");

        financeService.importWallet("alice", path);

        assertEquals(new BigDecimal("100"),
                financeService.getWallet("alice").getTotal(OperationType.EXPENSE));
    }

    @Test
    void rejectsSnapshotOfAnotherUser() {
        Path path = Path.of("bob.json");
        walletRepository.write(new Wallet("bob"), path);

        assertThrows(IllegalArgumentException.class,
                () -> financeService.importWallet("alice", path));
    }
}
