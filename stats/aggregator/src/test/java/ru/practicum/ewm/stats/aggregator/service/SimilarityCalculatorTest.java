package ru.practicum.ewm.stats.aggregator.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import ru.practicum.ewm.stats.avro.ActionTypeAvro;
import ru.practicum.ewm.stats.avro.EventSimilarityAvro;
import ru.practicum.ewm.stats.avro.UserActionAvro;

import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Проверка на примерах из теоретического урока: события A, B, C, D имеют id 1, 2, 3, 4.
 */
class SimilarityCalculatorTest {
    private static final long A = 1;
    private static final long B = 2;
    private static final long C = 3;
    private static final long D = 4;
    private static final double DELTA = 0.001;

    private SimilarityCalculator calculator;
    private Map<String, Double> lastScores;

    @BeforeEach
    void setUp() {
        calculator = new SimilarityCalculator();
        lastScores = new HashMap<>();

        // u1: просмотр A, лайк A, просмотр C
        apply(1, A, ActionTypeAvro.VIEW);
        apply(1, A, ActionTypeAvro.LIKE);
        apply(1, C, ActionTypeAvro.VIEW);
        // u2: лайк A, регистрация B, просмотр D
        apply(2, A, ActionTypeAvro.LIKE);
        apply(2, B, ActionTypeAvro.REGISTER);
        apply(2, D, ActionTypeAvro.VIEW);
        // u3: просмотр B, лайк B, просмотр C, просмотр B
        apply(3, B, ActionTypeAvro.VIEW);
        apply(3, B, ActionTypeAvro.LIKE);
        apply(3, C, ActionTypeAvro.VIEW);
        apply(3, B, ActionTypeAvro.VIEW);
        // u4: просмотр A, регистрация A, просмотр A, просмотр D
        apply(4, A, ActionTypeAvro.VIEW);
        apply(4, A, ActionTypeAvro.REGISTER);
        apply(4, A, ActionTypeAvro.VIEW);
        apply(4, D, ActionTypeAvro.VIEW);
        // u5: лайк B, регистрация C, лайк C, просмотр D
        apply(5, B, ActionTypeAvro.LIKE);
        apply(5, C, ActionTypeAvro.REGISTER);
        apply(5, C, ActionTypeAvro.LIKE);
        apply(5, D, ActionTypeAvro.VIEW);
    }

    @Test
    void similarity_ofAAndB_isRecalculatedOnlyByUserWithBothEvents() {
        // Последнее обновление пары A-B сделал u2 при регистрации на B:
        // S_min = 0.8, S_A = 2.0 (u1 и u2 по 1.0), S_B = 0.8
        assertEquals(0.8 / (Math.sqrt(2.0) * Math.sqrt(0.8)), lastScores.get(key(A, B)), DELTA);
    }

    @Test
    void update_returnsOnlyEventsOfSameUser() {
        // u3 взаимодействовал с B и C, но не с D: пары (A, D) в результате нет, хотя у A и D есть общие пользователи
        List<EventSimilarityAvro> result = calculator.update(action(3, A, ActionTypeAvro.VIEW));

        assertEquals(2, result.size());
        assertEquals(1, result.stream().filter(s -> s.getEventB() == B).count());
        assertEquals(1, result.stream().filter(s -> s.getEventB() == C).count());
    }

    @Test
    void update_greaterWeight_recalculatesSimilarityOfAAndD() {
        // u4 ставит лайк A: вес растёт с 0.8 до 1.0, сумма весов A становится 3.0
        List<EventSimilarityAvro> result = calculator.update(action(4, A, ActionTypeAvro.LIKE));

        double expected = 0.8 / (Math.sqrt(3.0) * Math.sqrt(1.2));
        assertEquals(0.421, expected, DELTA);
        assertEquals(expected, scoreOf(result, A, D), 1e-9);
    }

    @Test
    void update_lowerOrEqualWeight_returnsNothing() {
        assertTrue(calculator.update(action(4, A, ActionTypeAvro.VIEW)).isEmpty());
        assertTrue(calculator.update(action(1, A, ActionTypeAvro.LIKE)).isEmpty());
    }

    @Test
    void update_newEvent_returnsPairsOrderedByEventId() {
        // u1 уже взаимодействовал с A и C, теперь с событием 0 — пары (0, A) и (0, C)
        List<EventSimilarityAvro> result = calculator.update(action(1, 0, ActionTypeAvro.VIEW));

        assertEquals(2, result.size());
        for (EventSimilarityAvro similarity : result) {
            assertEquals(0L, similarity.getEventA());
            assertTrue(similarity.getEventA() < similarity.getEventB());
        }
    }

    @Test
    void update_eventWithoutCommonUsers_returnsNothing() {
        assertTrue(calculator.update(action(6, 10, ActionTypeAvro.LIKE)).isEmpty());
    }

    private void apply(long userId, long eventId, ActionTypeAvro type) {
        for (EventSimilarityAvro similarity : calculator.update(action(userId, eventId, type))) {
            lastScores.put(key(similarity.getEventA(), similarity.getEventB()), similarity.getScore());
        }
    }

    private static UserActionAvro action(long userId, long eventId, ActionTypeAvro type) {
        return UserActionAvro.newBuilder()
                .setUserId(userId)
                .setEventId(eventId)
                .setActionType(type)
                .setTimestamp(Instant.parse("2026-01-01T00:00:00Z"))
                .build();
    }

    private static String key(long eventA, long eventB) {
        return eventA + "-" + eventB;
    }

    private static double scoreOf(List<EventSimilarityAvro> result, long eventA, long eventB) {
        return result.stream()
                .filter(similarity -> similarity.getEventA() == eventA && similarity.getEventB() == eventB)
                .findFirst()
                .orElseThrow()
                .getScore();
    }
}
