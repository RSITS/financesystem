package com.finance.testing;

import com.finance.core.model.Operation;
import com.finance.core.model.Wallet;
import com.finance.core.repository.WalletRepository;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;

public class InMemoryWalletRepository implements WalletRepository {
    private final Map<String, Wallet> wallets = new HashMap<>();
    private final Map<Path, Wallet> snapshots = new HashMap<>();

    @Override
    public Optional<Wallet> load(String login) {
        return Optional.ofNullable(wallets.get(login));
    }

    @Override
    public void save(Wallet wallet) {
        wallets.put(wallet.getOwnerLogin(), wallet);
    }

    @Override
    public Wallet read(Path path) {
        Wallet wallet = snapshots.get(path);
        if (wallet == null) {
            throw new IllegalArgumentException("Снимок не найден.");
        }
        return copy(wallet);
    }

    @Override
    public void write(Wallet wallet, Path path) {
        snapshots.put(path, copy(wallet));
    }

    private Wallet copy(Wallet source) {
        Wallet copy = new Wallet(source.getOwnerLogin());
        copy.setCategories(source.getCategories());
        copy.setBudgets(source.getBudgets());
        source.getOperations().forEach(operation -> {
            Operation operationCopy = new Operation(operation.getType(), operation.getCategory(),
                    operation.getAmount(), operation.getDescription());
            operationCopy.setId(operation.getId());
            operationCopy.setTimestamp(operation.getTimestamp());
            copy.addOperation(operationCopy);
        });
        return copy;
    }
}
