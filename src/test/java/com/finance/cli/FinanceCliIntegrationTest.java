package com.finance.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.finance.core.repository.UserRepository;
import com.finance.core.repository.WalletRepository;
import com.finance.core.service.AuthService;
import com.finance.core.service.FinanceService;
import com.finance.core.service.NotificationService;
import com.finance.infra.storage.FileUserRepository;
import com.finance.infra.storage.FileWalletRepository;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringReader;
import java.io.StringWriter;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class FinanceCliIntegrationTest {
    @TempDir
    Path tempDirectory;

    @Test
    void executesCompleteFinancialWorkflow() throws IOException {
        Path data = tempDirectory.resolve("data");
        Path report = tempDirectory.resolve("report.txt");
        Path snapshot = tempDirectory.resolve("snapshot.json");
        String commands = """
                register alice secret
                login alice secret
                category add "Зарплата"
                category add "Еда"
                category add "Коммунальные услуги"
                income "Зарплата" 60000
                budget set "Еда" 4000
                expense "Еда" 300
                expense "Еда" 500 обед
                expense "Коммунальные услуги" 3000
                sum expense "Еда,Коммунальные услуги"
                report "%s"
                export "%s"
                logout
                login alice secret
                balance
                exit
                """.formatted(report, snapshot);

        String output = run(data, commands);

        assertTrue(output.contains("Расходы (Еда, Коммунальные услуги): 3800.00"));
        assertTrue(output.contains("Баланс: 56200.00"));
        assertTrue(Files.readString(report).contains("Остаток"));
        assertTrue(Files.exists(snapshot));
        assertTrue(Files.exists(data.resolve("wallets/alice.json")));
    }

    @Test
    void survivesInvalidCommandsAndInput() throws IOException {
        String output = run(tempDirectory.resolve("data"), """
                register a secret
                register alice secret
                login alice wrong
                login alice secret
                expense Нет 100
                category add Еда
                expense Еда abc
                expense Еда -5
                sum expense Еда,Неизвестная
                unknown
                help
                exit
                """);

        assertTrue(output.contains("Логин: 3–30"));
        assertTrue(output.contains("Неверный логин или пароль"));
        assertTrue(output.contains("Категория не найдена"));
        assertTrue(output.contains("Некорректная сумма"));
        assertTrue(output.contains("положительным"));
        assertTrue(output.contains("Категории не найдены"));
        assertTrue(output.contains("Неизвестная команда"));
        assertTrue(output.contains("Данные сохранены"));
    }

    @Test
    void transfersMoneyAndLoadsRecipientWalletAfterRestart() throws IOException {
        Path data = tempDirectory.resolve("data");
        run(data, """
                register alice secret
                register bob secret
                login alice secret
                category add Зарплата
                income Зарплата 1000
                transfer bob 250
                exit
                """);

        String output = run(data, """
                login bob secret
                balance
                operations
                exit
                """);

        assertTrue(output.contains("Баланс: 250.00"));
        assertTrue(output.contains("Перевод от пользователя alice"));
        assertEquals(new BigDecimal("750.00").stripTrailingZeros(), new FileWalletRepository(data)
                .load("alice").orElseThrow().getBalance().setScale(2).stripTrailingZeros());
    }

    @Test
    void importsExportedSnapshotThroughCli() throws IOException {
        Path data = tempDirectory.resolve("data");
        Path snapshot = tempDirectory.resolve("wallet.json");
        String output = run(data, """
                register alice secret
                login alice secret
                category add Еда
                expense Еда 100
                export "%s"
                expense Еда 50
                import "%s"
                sum expense
                exit
                """.formatted(snapshot, snapshot));

        assertTrue(output.contains("Расходы (все категории): 100.00"));
    }

    private String run(Path data, String commands) throws IOException {
        UserRepository userRepository = new FileUserRepository(data);
        WalletRepository walletRepository = new FileWalletRepository(data);
        FinanceCli cli = new FinanceCli(
                new AuthService(userRepository),
                new FinanceService(walletRepository, userRepository, new NotificationService()));
        StringWriter output = new StringWriter();
        cli.run(new BufferedReader(new StringReader(commands)), new PrintWriter(output));
        return output.toString();
    }
}
