package ru.practicum.stats.client.grpc;

/**
 * Сервис сбора или анализа статистики недоступен либо вернул ошибку.
 */
public class StatsClientException extends RuntimeException {

    public StatsClientException(String message, Throwable cause) {
        super(message, cause);
    }
}
