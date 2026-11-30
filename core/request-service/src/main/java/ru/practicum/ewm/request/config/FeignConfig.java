package ru.practicum.ewm.request.config;

import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Configuration;
import ru.practicum.ewm.api.client.EventClient;
import ru.practicum.ewm.api.client.UserClient;

/**
 * Feign-клиенты других сервисов, которые использует этот сервис.
 * Вынесено из класса приложения, чтобы не мешать срезам тестов (@WebMvcTest).
 */
@Configuration
@EnableFeignClients(clients = {UserClient.class, EventClient.class})
public class FeignConfig {
}
