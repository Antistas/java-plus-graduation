package ru.practicum.ewm.stats.analyzer.repository;

/**
 * Сумма весов взаимодействий пользователей с мероприятием.
 */
public interface EventWeightSum {
    Long getEventId();

    Double getTotal();
}
