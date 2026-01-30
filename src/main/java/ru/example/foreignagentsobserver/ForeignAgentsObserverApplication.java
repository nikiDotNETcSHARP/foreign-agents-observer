package ru.example.foreignagentsobserver;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
public class ForeignAgentsObserverApplication {

    public static void main(String[] args) {
        SpringApplication.run(ForeignAgentsObserverApplication.class, args);
    }

}
