package ru.practicum.ewm.stats.analyzer.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Параметры алгоритма рекомендаций.
 *
 * @param recentInteractionsLimit сколько последних взаимодействий пользователя учитывается при подборе кандидатов
 * @param neighborsCount          сколько ближайших просмотренных мероприятий участвует в предсказании оценки
 */
@ConfigurationProperties(prefix = "analyzer.recommendations")
public record RecommendationProperties(int recentInteractionsLimit, int neighborsCount) {
}
