package ru.practicum.ewm.event.config;

import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.context.annotation.Configuration;
import ru.practicum.ewm.api.client.RatingClient;
import ru.practicum.ewm.api.client.RequestClient;
import ru.practicum.ewm.api.client.UserClient;

/**
 * Feign-клиенты других сервисов, которые использует этот сервис.
 * Вынесено из класса приложения, чтобы не мешать срезам тестов (@WebMvcTest).
 */
@Configuration
@EnableFeignClients(clients = {UserClient.class, RequestClient.class, RatingClient.class})
public class FeignConfig {
}
