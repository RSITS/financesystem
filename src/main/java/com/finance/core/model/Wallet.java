package com.finance.core.model;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public class Wallet {
    private String ownerLogin;
    private Set<String> categories = new LinkedHashSet<>();
    private List<Operation> operations = new ArrayList<>();
    private Map<String, BigDecimal> budgets = new LinkedHashMap<>();

    public Wallet() {
    }

    public Wallet(String ownerLogin) {
        this.ownerLogin = ownerLogin;
    }

    public String getOwnerLogin() {
        return ownerLogin;
    }

    public void setOwnerLogin(String ownerLogin) {
        this.ownerLogin = ownerLogin;
    }

    public Set<String> getCategories() {
        return categories;
    }

    public void setCategories(Set<String> categories) {
        this.categories = new LinkedHashSet<>(categories);
    }

    public List<Operation> getOperations() {
        return operations;
    }

    public void setOperations(List<Operation> operations) {
        this.operations = new ArrayList<>(operations);
    }

    public Map<String, BigDecimal> getBudgets() {
        return budgets;
    }

    public void setBudgets(Map<String, BigDecimal> budgets) {
        this.budgets = new LinkedHashMap<>(budgets);
    }

    public void addCategory(String category) {
        categories.add(category);
    }

    public void renameCategory(String oldName, String newName) {
        categories.remove(oldName);
        categories.add(newName);
        operations.stream()
                .filter(operation -> operation.getCategory().equals(oldName))
                .forEach(operation -> operation.setCategory(newName));
        BigDecimal budget = budgets.remove(oldName);
        if (budget != null) {
            budgets.put(newName, budget);
        }
    }

    public void removeCategory(String category) {
        categories.remove(category);
    }

    public void addOperation(Operation operation) {
        operations.add(operation);
    }

    public void setBudget(String category, BigDecimal amount) {
        budgets.put(category, amount);
    }

    public void removeBudget(String category) {
        budgets.remove(category);
    }

    @JsonIgnore
    public BigDecimal getBalance() {
        return getTotal(OperationType.INCOME).subtract(getTotal(OperationType.EXPENSE));
    }

    public BigDecimal getTotal(OperationType type) {
        return operations.stream()
                .filter(operation -> operation.getType() == type)
                .map(Operation::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal getTotal(OperationType type, Collection<String> selectedCategories) {
        return operations.stream()
                .filter(operation -> operation.getType() == type)
                .filter(operation -> selectedCategories.contains(operation.getCategory()))
                .map(Operation::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public BigDecimal getExpenses(String category) {
        return operations.stream()
                .filter(operation -> operation.getType() == OperationType.EXPENSE)
                .filter(operation -> operation.getCategory().equals(category))
                .map(Operation::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    public Map<String, BigDecimal> getCategoryTotals(OperationType type) {
        Map<String, BigDecimal> totals = new LinkedHashMap<>();
        operations.stream()
                .filter(operation -> operation.getType() == type)
                .forEach(operation -> totals.merge(
                        operation.getCategory(), operation.getAmount(), BigDecimal::add));
        return totals;
    }
}
