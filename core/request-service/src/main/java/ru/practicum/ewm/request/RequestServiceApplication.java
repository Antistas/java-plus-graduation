package ru.practicum.ewm.request;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Управление заявками на участие в событиях.
 */
@SpringBootApplication(scanBasePackages = {"ru.practicum.ewm.request", "ru.practicum.ewm.api"})
public class RequestServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(RequestServiceApplication.class, args);
    }
}
