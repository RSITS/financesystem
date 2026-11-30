package com.finance.core.service;

import com.finance.core.model.Operation;
import com.finance.core.model.OperationType;
import com.finance.core.model.Wallet;
import com.finance.core.repository.UserRepository;
import com.finance.core.repository.WalletRepository;
import java.math.BigDecimal;
import java.nio.file.Path;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class FinanceService {
    private static final String TRANSFER_CATEGORY = "Переводы";
    private final WalletRepository walletRepository;
    private final UserRepository userRepository;
    private final NotificationService notificationService;
    private final Map<String, Wallet> activeWallets = new HashMap<>();

    public FinanceService(
            WalletRepository walletRepository,
            UserRepository userRepository,
            NotificationService notificationService) {
        this.walletRepository = walletRepository;
        this.userRepository = userRepository;
        this.notificationService = notificationService;
    }

    public Wallet loadWallet(String login) {
        return activeWallets.computeIfAbsent(
                login, key -> walletRepository.load(key).orElseGet(() -> new Wallet(key)));
    }

    public Wallet getWallet(String login) {
        return loadWallet(login);
    }

    public void saveAndUnload(String login) {
        Wallet wallet = activeWallets.remove(login);
        if (wallet != null) {
            walletRepository.save(wallet);
        }
    }

    public void addCategory(String login, String name) {
        Wallet wallet = getWallet(login);
        String category = validateCategoryName(name);
        if (wallet.getCategories().contains(category)) {
            throw new IllegalArgumentException("Такая категория уже существует.");
        }
        wallet.addCategory(category);
    }

    public void renameCategory(String login, String oldName, String newName) {
        Wallet wallet = getWallet(login);
        String oldCategory = requireCategory(wallet, oldName);
        String newCategory = validateCategoryName(newName);
        if (wallet.getCategories().contains(newCategory)) {
            throw new IllegalArgumentException("Категория с новым названием уже существует.");
        }
        wallet.renameCategory(oldCategory, newCategory);
    }

    public void deleteCategory(String login, String name) {
        Wallet wallet = getWallet(login);
        String category = requireCategory(wallet, name);
        boolean hasOperations = wallet.getOperations().stream()
                .anyMatch(operation -> operation.getCategory().equals(category));
        if (hasOperations || wallet.getBudgets().containsKey(category)) {
            throw new IllegalArgumentException(
                    "Нельзя удалить категорию, пока у неё есть операции или бюджет.");
        }
        wallet.removeCategory(category);
    }

    public List<String> setBudget(String login, String categoryName, BigDecimal amount) {
        Wallet wallet = getWallet(login);
        String category = requireCategory(wallet, categoryName);
        requirePositive(amount);
        wallet.setBudget(category, amount);
        return notificationService.checkBudget(wallet, category);
    }

    public void removeBudget(String login, String categoryName) {
        Wallet wallet = getWallet(login);
        String category = requireCategory(wallet, categoryName);
        if (!wallet.getBudgets().containsKey(category)) {
            throw new IllegalArgumentException("Для этой категории бюджет не установлен.");
        }
        wallet.removeBudget(category);
    }

    public void addIncome(
            String login, String categoryName, BigDecimal amount, String description) {
        Wallet wallet = getWallet(login);
        String category = requireCategory(wallet, categoryName);
        requirePositive(amount);
        wallet.addOperation(new Operation(
                OperationType.INCOME, category, amount, normalizeDescription(description)));
    }

    public List<String> addExpense(
            String login, String categoryName, BigDecimal amount, String description) {
        Wallet wallet = getWallet(login);
        String category = requireCategory(wallet, categoryName);
        requirePositive(amount);
        wallet.addOperation(new Operation(
                OperationType.EXPENSE, category, amount, normalizeDescription(description)));
        return notificationService.afterExpense(wallet, category);
    }

    public BigDecimal getTotal(
            String login, OperationType type, Collection<String> selectedCategories) {
        Wallet wallet = getWallet(login);
        if (selectedCategories == null || selectedCategories.isEmpty()) {
            return wallet.getTotal(type);
        }
        List<String> missing = selectedCategories.stream()
                .filter(category -> !wallet.getCategories().contains(category))
                .toList();
        if (!missing.isEmpty()) {
            throw new IllegalArgumentException("Категории не найдены: " + String.join(", ", missing));
        }
        return wallet.getTotal(type, selectedCategories);
    }

    public List<String> transfer(String senderLogin, String recipientLogin, BigDecimal amount) {
        requirePositive(amount);
        if (senderLogin.equals(recipientLogin)) {
            throw new IllegalArgumentException("Нельзя перевести деньги самому себе.");
        }
        userRepository.findByLogin(recipientLogin)
                .orElseThrow(() -> new IllegalArgumentException("Пользователь-получатель не найден."));
        Wallet sender = getWallet(senderLogin);
        if (sender.getBalance().compareTo(amount) < 0) {
            throw new IllegalArgumentException("Недостаточно средств для перевода.");
        }
        Wallet recipient = getWallet(recipientLogin);
        sender.addCategory(TRANSFER_CATEGORY);
        recipient.addCategory(TRANSFER_CATEGORY);
        sender.addOperation(new Operation(OperationType.EXPENSE, TRANSFER_CATEGORY, amount,
                "Перевод пользователю " + recipientLogin));
        recipient.addOperation(new Operation(OperationType.INCOME, TRANSFER_CATEGORY, amount,
                "Перевод от пользователя " + senderLogin));
        walletRepository.save(recipient);
        return notificationService.checkGeneralLimits(sender);
    }

    public void exportWallet(String login, Path path) {
        walletRepository.write(getWallet(login), path);
    }

    public void importWallet(String login, Path path) {
        Wallet imported = walletRepository.read(path);
        validateImportedWallet(imported, login);
        activeWallets.put(login, imported);
    }

    private void validateImportedWallet(Wallet wallet, String login) {
        if (wallet == null || !login.equals(wallet.getOwnerLogin())) {
            throw new IllegalArgumentException("Снимок принадлежит другому пользователю или повреждён.");
        }
        if (wallet.getCategories() == null || wallet.getOperations() == null
                || wallet.getBudgets() == null) {
            throw new IllegalArgumentException("Снимок кошелька повреждён.");
        }
        wallet.getOperations().forEach(operation -> {
            if (operation.getId() == null || operation.getType() == null
                    || operation.getTimestamp() == null || operation.getAmount() == null
                    || operation.getAmount().compareTo(BigDecimal.ZERO) <= 0
                    || !wallet.getCategories().contains(operation.getCategory())) {
                throw new IllegalArgumentException("Снимок содержит некорректную операцию.");
            }
        });
        wallet.getBudgets().forEach((category, amount) -> {
            if (!wallet.getCategories().contains(category) || amount == null
                    || amount.compareTo(BigDecimal.ZERO) <= 0) {
                throw new IllegalArgumentException("Снимок содержит некорректный бюджет.");
            }
        });
    }

    private String requireCategory(Wallet wallet, String name) {
        String category = name == null ? "" : name.trim();
        if (!wallet.getCategories().contains(category)) {
            throw new IllegalArgumentException("Категория не найдена: " + category);
        }
        return category;
    }

    private String validateCategoryName(String name) {
        String category = name == null ? "" : name.trim();
        if (category.isEmpty() || category.length() > 40 || category.contains(",")) {
            throw new IllegalArgumentException(
                    "Название категории: 1–40 символов, без запятой.");
        }
        return category;
    }

    private void requirePositive(BigDecimal amount) {
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Сумма должна быть положительным числом.");
        }
    }

    private String normalizeDescription(String description) {
        String normalized = description == null ? "" : description.trim();
        if (normalized.length() > 120) {
            throw new IllegalArgumentException("Описание не должно превышать 120 символов.");
        }
        return normalized;
    }
}
