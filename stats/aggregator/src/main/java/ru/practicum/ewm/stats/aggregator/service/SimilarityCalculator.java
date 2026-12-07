package ru.practicum.ewm.stats.aggregator.service;

import ru.practicum.ewm.stats.avro.ActionTypeAvro;
import ru.practicum.ewm.stats.avro.EventSimilarityAvro;
import ru.practicum.ewm.stats.avro.UserActionAvro;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Инкрементальный расчёт косинусного сходства мероприятий.
 *
 * <pre>
 * similarity(A, B) = S_min(A, B) / (sqrt(S_A) * sqrt(S_B))
 * </pre>
 *
 * где S_min — сумма по пользователям минимальных весов для пары мероприятий,
 * S_A и S_B — суммы весов всех пользователей для каждого мероприятия.
 * Вес пары «пользователь — мероприятие» — максимальный вес из всех его действий.
 *
 * <p>Состояние хранится в памяти, класс не потокобезопасен: все вызовы
 * делаются из одного потока обработки сообщений.
 */
public class SimilarityCalculator {
    private static final double VIEW_WEIGHT = 0.4;
    private static final double REGISTER_WEIGHT = 0.8;
    private static final double LIKE_WEIGHT = 1.0;

    /** Вес пользователя для мероприятия: мероприятие → (пользователь → максимальный вес). */
    private final Map<Long, Map<Long, Double>> weights = new HashMap<>();

    /** Сумма весов всех пользователей для мероприятия: мероприятие → S. */
    private final Map<Long, Double> eventSums = new HashMap<>();

    /** Сумма минимальных весов пары: меньший id → (больший id → S_min). */
    private final Map<Long, Map<Long, Double>> minWeightsSums = new HashMap<>();

    /**
     * Учитывает действие пользователя и возвращает новые значения сходства
     * мероприятия, с которым совершено действие, со всеми остальными мероприятиями,
     * у которых есть общие пользователи.
     *
     * <p>Если вес пользователя для мероприятия не вырос, пересчитывать нечего и результат пуст.
     */
    public List<EventSimilarityAvro> update(UserActionAvro action) {
        long eventId = action.getEventId();
        long userId = action.getUserId();
        double newWeight = weightOf(action.getActionType());

        Map<Long, Double> eventWeights = weights.computeIfAbsent(eventId, key -> new HashMap<>());
        double oldWeight = eventWeights.getOrDefault(userId, 0.0);
        if (newWeight <= oldWeight) {
            return List.of();
        }

        eventWeights.put(userId, newWeight);
        eventSums.merge(eventId, newWeight - oldWeight, Double::sum);
        updateMinWeightsSums(eventId, userId, oldWeight, newWeight);

        return calculateSimilarities(action);
    }

    /**
     * Для каждого другого мероприятия, с которым взаимодействовал пользователь,
     * заменяет в сумме минимальных весов старый вклад пользователя на новый.
     */
    private void updateMinWeightsSums(long eventId, long userId, double oldWeight, double newWeight) {
        for (Map.Entry<Long, Map<Long, Double>> entry : weights.entrySet()) {
            long otherEventId = entry.getKey();
            Double otherWeight = entry.getValue().get(userId);
            if (otherEventId == eventId || otherWeight == null) {
                continue;
            }
            double delta = Math.min(newWeight, otherWeight) - Math.min(oldWeight, otherWeight);
            if (delta != 0) {
                putMinWeightsSum(eventId, otherEventId, getMinWeightsSum(eventId, otherEventId) + delta);
            }
        }
    }

    /**
     * Сумма весов мероприятия изменилась, поэтому сходство нужно пересчитать
     * для каждой пары, у которой есть общие пользователи: при нулевой сумме
     * минимальных весов сходство равно нулю и не меняется.
     */
    private List<EventSimilarityAvro> calculateSimilarities(UserActionAvro action) {
        long eventId = action.getEventId();
        double eventSum = eventSums.get(eventId);
        List<EventSimilarityAvro> result = new ArrayList<>();
        for (Map.Entry<Long, Double> entry : eventSums.entrySet()) {
            long otherEventId = entry.getKey();
            double minWeightsSum = getMinWeightsSum(eventId, otherEventId);
            if (otherEventId == eventId || minWeightsSum <= 0) {
                continue;
            }
            double score = minWeightsSum / (Math.sqrt(eventSum) * Math.sqrt(entry.getValue()));
            result.add(EventSimilarityAvro.newBuilder()
                    .setEventA(Math.min(eventId, otherEventId))
                    .setEventB(Math.max(eventId, otherEventId))
                    .setScore(score)
                    .setTimestamp(action.getTimestamp())
                    .build());
        }
        return result;
    }

    private double getMinWeightsSum(long eventA, long eventB) {
        long first = Math.min(eventA, eventB);
        long second = Math.max(eventA, eventB);
        return minWeightsSums.getOrDefault(first, Map.of()).getOrDefault(second, 0.0);
    }

    private void putMinWeightsSum(long eventA, long eventB, double sum) {
        long first = Math.min(eventA, eventB);
        long second = Math.max(eventA, eventB);
        minWeightsSums.computeIfAbsent(first, key -> new HashMap<>()).put(second, sum);
    }

    private static double weightOf(ActionTypeAvro actionType) {
        return switch (actionType) {
            case VIEW -> VIEW_WEIGHT;
            case REGISTER -> REGISTER_WEIGHT;
            case LIKE -> LIKE_WEIGHT;
        };
    }
}
