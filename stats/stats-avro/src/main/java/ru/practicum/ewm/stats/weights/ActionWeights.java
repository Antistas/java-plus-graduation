package ru.practicum.ewm.stats.weights;

import ru.practicum.ewm.stats.avro.ActionTypeAvro;

/**
 * Веса действий пользователей: чем сильнее интерес, тем больше вес.
 * Общие для Aggregator и Analyzer, чтобы расчёт сходства и рекомендации опирались на одни значения.
 */
public final class ActionWeights {
    public static final double VIEW = 0.4;
    public static final double REGISTER = 0.8;
    public static final double LIKE = 1.0;

    private ActionWeights() {
    }

    public static double of(ActionTypeAvro actionType) {
        return switch (actionType) {
            case VIEW -> VIEW;
            case REGISTER -> REGISTER;
            case LIKE -> LIKE;
        };
    }
}
