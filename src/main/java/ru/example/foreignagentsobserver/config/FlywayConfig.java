package ru.example.foreignagentsobserver.config;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.flywaydb.core.Flyway;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;

@Component
@RequiredArgsConstructor
public class FlywayConfig {

    private final DataSource dataSource;

    @PostConstruct
    public void migrate() {
        System.out.println("=== Starting Flyway migration ===");

        Flyway flyway = Flyway.configure()
                .dataSource(dataSource)
                .locations("classpath:migrations")
                .schemas("SYSTEM")
                .baselineOnMigrate(true)
                .validateOnMigrate(true)
                .cleanDisabled(false)
                .load();

        flyway.migrate();

        System.out.println("=== Flyway migration completed ===");
    }
}