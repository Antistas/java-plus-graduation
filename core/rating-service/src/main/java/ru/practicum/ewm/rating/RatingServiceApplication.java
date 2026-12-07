package ru.practicum.ewm.rating;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Дополнительная функциональность: лайки и дизлайки событий.
 */
@SpringBootApplication(scanBasePackages = {"ru.practicum.ewm.rating", "ru.practicum.ewm.api"})
public class RatingServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(RatingServiceApplication.class, args);
    }
}
