package ru.practicum.ewm.event;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Управление мероприятиями: события, категории, подборки.
 */
@SpringBootApplication(scanBasePackages = {"ru.practicum.ewm.event", "ru.practicum.ewm.api"})
public class EventServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(EventServiceApplication.class, args);
    }
}
