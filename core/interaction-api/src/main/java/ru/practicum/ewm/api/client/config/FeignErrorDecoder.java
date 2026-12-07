package ru.practicum.ewm.api.client.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import feign.Response;
import feign.codec.ErrorDecoder;
import lombok.extern.slf4j.Slf4j;
import ru.practicum.ewm.api.exception.ApiError;
import ru.practicum.ewm.api.exception.BadRequestException;
import ru.practicum.ewm.api.exception.ConflictException;
import ru.practicum.ewm.api.exception.NotFoundException;

import java.io.IOException;
import java.io.InputStream;

/**
 * Превращает бизнес-ошибки другого сервиса (400, 404, 409) в те же исключения,
 * что и локальные. Благодаря этому клиент через шлюз получает исходный код ответа,
 * а не 500. Остальные ошибки (5xx, недоступность) обрабатываются стандартно
 * и уходят в fallback.
 */
@Slf4j
public class FeignErrorDecoder implements ErrorDecoder {
    private final ObjectMapper objectMapper;
    private final ErrorDecoder defaultDecoder = new ErrorDecoder.Default();

    public FeignErrorDecoder(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public Exception decode(String methodKey, Response response) {
        return switch (response.status()) {
            case 400 -> new BadRequestException(readMessage(methodKey, response));
            case 404 -> new NotFoundException(readMessage(methodKey, response));
            case 409 -> new ConflictException(readMessage(methodKey, response));
            default -> defaultDecoder.decode(methodKey, response);
        };
    }

    private String readMessage(String methodKey, Response response) {
        String fallbackMessage = methodKey + " responded with status " + response.status();
        if (response.body() == null) {
            return fallbackMessage;
        }
        try (InputStream body = response.body().asInputStream()) {
            ApiError error = objectMapper.readValue(body, ApiError.class);
            return error.message() == null ? fallbackMessage : error.message();
        } catch (IOException exception) {
            log.debug("Unable to read error body of {}", methodKey, exception);
            return fallbackMessage;
        }
    }
}
