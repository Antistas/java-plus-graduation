package ru.practicum.ewm.stats.analyzer.service;

/**
 * Мероприятие с числовой оценкой. Смысл оценки зависит от запроса: предсказанная оценка,
 * коэффициент сходства или сумма весов взаимодействий.
 */
public record RecommendedEvent(long eventId, double score) {
}
