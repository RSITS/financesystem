package com.finance.core.repository;

import com.finance.core.model.User;
import java.util.Optional;

public interface UserRepository {
    Optional<User> findByLogin(String login);

    void save(User user);
}
