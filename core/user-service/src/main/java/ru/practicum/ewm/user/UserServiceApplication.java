package ru.practicum.ewm.user;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Администрирование пользователей.
 * Пакет ru.practicum.ewm.api подключает общий обработчик ошибок и настройки Feign.
 */
@SpringBootApplication(scanBasePackages = {"ru.practicum.ewm.user", "ru.practicum.ewm.api"})
public class UserServiceApplication {
    public static void main(String[] args) {
        SpringApplication.run(UserServiceApplication.class, args);
    }
}
