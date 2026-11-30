package com.finance.infra.storage;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.finance.core.model.Operation;
import com.finance.core.model.OperationType;
import com.finance.core.model.User;
import com.finance.core.model.Wallet;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FileStorageIntegrationTest {
    @TempDir
    Path tempDirectory;

    @Test
    void persistsUsersBetweenRepositoryInstances() {
        FileUserRepository repository = new FileUserRepository(tempDirectory);
        repository.save(new User("alice", "hash"));

        FileUserRepository loadedRepository = new FileUserRepository(tempDirectory);

        assertEquals("hash", loadedRepository.findByLogin("alice").orElseThrow().getPasswordHash());
    }

    @Test
    void savesAndLoadsWalletWithAllState() {
        FileWalletRepository repository = new FileWalletRepository(tempDirectory);
        Wallet wallet = new Wallet("alice");
        wallet.addCategory("Еда");
        wallet.addOperation(new Operation(
                OperationType.EXPENSE, "Еда", new BigDecimal("125.50"), "обед"));
        wallet.setBudget("Еда", new BigDecimal("1000"));

        repository.save(wallet);
        Wallet loaded = repository.load("alice").orElseThrow();

        assertEquals(new BigDecimal("-125.50"), loaded.getBalance());
        assertEquals("обед", loaded.getOperations().get(0).getDescription());
        assertEquals(new BigDecimal("1000"), loaded.getBudgets().get("Еда"));
        assertTrue(Files.exists(tempDirectory.resolve("wallets/alice.json")));
    }

    @Test
    void exportsAndReadsSnapshotAtCustomPath() {
        FileWalletRepository repository = new FileWalletRepository(tempDirectory);
        Wallet wallet = new Wallet("alice");
        wallet.addCategory("Зарплата");
        wallet.addOperation(new Operation(
                OperationType.INCOME, "Зарплата", new BigDecimal("5000"), ""));
        Path snapshot = tempDirectory.resolve("exports/wallet.json");

        repository.write(wallet, snapshot);
        Wallet loaded = repository.read(snapshot);

        assertEquals(new BigDecimal("5000"), loaded.getBalance());
    }
}
