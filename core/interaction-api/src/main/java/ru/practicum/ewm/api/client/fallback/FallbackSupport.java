package ru.practicum.ewm.api.client.fallback;

import ru.practicum.ewm.api.exception.BadRequestException;
import ru.practicum.ewm.api.exception.ConflictException;
import ru.practicum.ewm.api.exception.NotFoundException;
import ru.practicum.ewm.api.exception.ServiceUnavailableException;

/**
 * Общие правила для fallback-ов Feign-клиентов.
 *
 * <p>Fallback вызывается при любой ошибке вызова, в том числе когда зависимый сервис
 * ответил бизнес-ошибкой (404, 409, 400). Такие ошибки нужно пробросить клиенту как есть,
 * а резервное значение использовать только при недоступности сервиса.
 */
final class FallbackSupport {
    private static final int MAX_CAUSE_DEPTH = 5;

    private FallbackSupport() {
    }

    static void rethrowBusinessError(Throwable cause) {
        // Ошибка может прийти обёрнутой (например, при выполнении вызова в другом потоке)
        Throwable current = cause;
        for (int depth = 0; current != null && depth < MAX_CAUSE_DEPTH; depth++) {
            if (current instanceof NotFoundException
                    || current instanceof ConflictException
                    || current instanceof BadRequestException) {
                throw (RuntimeException) current;
            }
            current = current.getCause();
        }
    }

    static ServiceUnavailableException unavailable(String serviceName, Throwable cause) {
        rethrowBusinessError(cause);
        return new ServiceUnavailableException("Service " + serviceName + " is unavailable", cause);
    }
}
