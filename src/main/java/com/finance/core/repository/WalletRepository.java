package com.finance.core.repository;

import com.finance.core.model.Wallet;
import java.nio.file.Path;
import java.util.Optional;

public interface WalletRepository {
    Optional<Wallet> load(String login);

    void save(Wallet wallet);

    Wallet read(Path path);

    void write(Wallet wallet, Path path);
}
