package com.finance.infra.storage;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.finance.core.model.User;
import com.finance.core.repository.UserRepository;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public class FileUserRepository implements UserRepository {
    private final Path usersFile;
    private final ObjectMapper objectMapper;
    private final Map<String, User> users = new HashMap<>();

    public FileUserRepository(Path dataDirectory) {
        this.usersFile = dataDirectory.resolve("users.json");
        this.objectMapper = JsonSupport.createMapper();
        loadUsers();
    }

    @Override
    public Optional<User> findByLogin(String login) {
        return Optional.ofNullable(users.get(login));
    }

    @Override
    public void save(User user) {
        users.put(user.getLogin(), user);
        try {
            Path parent = usersFile.getParent();
            if (parent != null) {
                Files.createDirectories(parent);
            }
            objectMapper.writerWithDefaultPrettyPrinter()
                    .writeValue(usersFile.toFile(), new ArrayList<>(users.values()));
        } catch (IOException exception) {
            throw new StorageException("Не удалось сохранить пользователей.", exception);
        }
    }

    private void loadUsers() {
        if (!Files.exists(usersFile)) {
            return;
        }
        try {
            List<User> loaded = objectMapper.readValue(
                    usersFile.toFile(), new TypeReference<List<User>>() { });
            loaded.forEach(user -> users.put(user.getLogin(), user));
        } catch (IOException exception) {
            throw new StorageException("Не удалось загрузить пользователей.", exception);
        }
    }
}
