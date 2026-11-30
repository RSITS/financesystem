package com.finance;

import com.finance.cli.FinanceCli;
import com.finance.core.repository.UserRepository;
import com.finance.core.repository.WalletRepository;
import com.finance.core.service.AuthService;
import com.finance.core.service.FinanceService;
import com.finance.core.service.NotificationService;
import com.finance.infra.storage.FileUserRepository;
import com.finance.infra.storage.FileWalletRepository;
import com.finance.infra.storage.StorageException;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;

public class Main {
    public static void main(String[] args) {
        Path dataDirectory = Path.of(args.length > 0 ? args[0] : "data");
        try {
            UserRepository userRepository = new FileUserRepository(dataDirectory);
            WalletRepository walletRepository = new FileWalletRepository(dataDirectory);
            AuthService authService = new AuthService(userRepository);
            FinanceService financeService = new FinanceService(
                    walletRepository, userRepository, new NotificationService());
            FinanceCli cli = new FinanceCli(authService, financeService);
            BufferedReader reader = new BufferedReader(
                    new InputStreamReader(System.in, StandardCharsets.UTF_8));
            cli.run(reader, new PrintWriter(System.out, true, StandardCharsets.UTF_8));
        } catch (IOException | StorageException exception) {
            System.err.println("Ошибка приложения: " + exception.getMessage());
        }
    }
}
