package com.finance.infra.storage;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.finance.core.model.Wallet;
import com.finance.core.repository.WalletRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

public class FileWalletRepository implements WalletRepository {
    private final Path walletsDirectory;
    private final ObjectMapper objectMapper;

    public FileWalletRepository(Path dataDirectory) {
        this.walletsDirectory = dataDirectory.resolve("wallets");
        this.objectMapper = JsonSupport.createMapper();
    }

    @Override
    public Optional<Wallet> load(String login) {
        Path path = walletsDirectory.resolve(login + ".json");
        return Files.exists(path) ? Optional.of(read(path)) : Optional.empty();
    }

    @Override
    public void save(Wallet wallet) {
        write(wallet, walletsDirectory.resolve(wallet.getOwnerLogin() + ".json"));
    }

    @Override
    public Wallet read(Path path) {
        try {
            return objectMapper.readValue(path.toFile(), Wallet.class);
        } catch (IOException exception) {
            throw new StorageException("Не удалось прочитать файл кошелька: " + path, exception);
        }
    }

    @Override
    public void write(Wallet wallet, Path path) {
        try {
            Path parent = path.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(path.toFile(), wallet);
        } catch (IOException exception) {
            throw new StorageException("Не удалось записать файл кошелька: " + path, exception);
        }
    }
}
