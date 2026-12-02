package ru.practicum.ewm.api.exception;

/**
 * Зависимый микросервис недоступен, а резервного значения для операции нет.
 */
public class ServiceUnavailableException extends RuntimeException {
    public ServiceUnavailableException(String message, Throwable cause) {
        super(message, cause);
    }
}
