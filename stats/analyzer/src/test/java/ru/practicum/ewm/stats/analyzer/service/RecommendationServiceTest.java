package ru.practicum.ewm.stats.analyzer.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.data.domain.Pageable;
import ru.practicum.ewm.stats.analyzer.config.RecommendationProperties;
import ru.practicum.ewm.stats.analyzer.model.EventSimilarity;
import ru.practicum.ewm.stats.analyzer.model.UserInteraction;
import ru.practicum.ewm.stats.analyzer.repository.EventSimilarityRepository;
import ru.practicum.ewm.stats.analyzer.repository.EventWeightSum;
import ru.practicum.ewm.stats.analyzer.repository.UserInteractionRepository;

import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class RecommendationServiceTest {
    private static final long USER = 1;
    private static final long A = 10;
    private static final long B = 11;
    private static final long C = 12;
    private static final long D = 13;

    private UserInteractionRepository interactions;
    private EventSimilarityRepository similarities;
    private RecommendationService service;

    @BeforeEach
    void setUp() {
        interactions = mock(UserInteractionRepository.class);
        similarities = mock(EventSimilarityRepository.class);
        service = new RecommendationService(interactions, similarities, new RecommendationProperties(10, 5));
    }

    @Test
    void getSimilarEvents_excludesSeenEventsAndSortsByScore() {
        when(similarities.findAllByEventIds(anyCollection())).thenReturn(List.of(
                similarity(A, B, 0.5), similarity(A, C, 0.9), similarity(A, D, 0.7)));
        // Пользователь уже взаимодействовал с C
        when(interactions.findByUserIdAndEventIdIn(anyLong(), anyCollection()))
                .thenReturn(List.of(interaction(C, 1.0)));

        List<RecommendedEvent> result = service.getSimilarEvents(A, USER, 10);

        assertEquals(List.of(new RecommendedEvent(D, 0.7), new RecommendedEvent(B, 0.5)), result);
    }

    @Test
    void getSimilarEvents_respectsMaxResults() {
        when(similarities.findAllByEventIds(anyCollection())).thenReturn(List.of(
                similarity(A, B, 0.5), similarity(A, C, 0.9), similarity(A, D, 0.7)));
        when(interactions.findByUserIdAndEventIdIn(anyLong(), anyCollection())).thenReturn(List.of());

        List<RecommendedEvent> result = service.getSimilarEvents(A, USER, 2);

        assertEquals(List.of(new RecommendedEvent(C, 0.9), new RecommendedEvent(D, 0.7)), result);
    }

    @Test
    void getRecommendationsForUser_withoutInteractions_returnsEmpty() {
        when(interactions.findByUserIdOrderByUpdatedAtDesc(anyLong(), any(Pageable.class))).thenReturn(List.of());

        assertTrue(service.getRecommendationsForUser(USER, 10).isEmpty());
    }

    @Test
    void getRecommendationsForUser_predictsRatingAsInLesson() {
        // Пользователь оценил B (0.8), C (0.4), D (0.8); сходство с новым мероприятием A: 0.9, 0.7, 0.6
        List<UserInteraction> rated = List.of(interaction(B, 0.8), interaction(C, 0.4), interaction(D, 0.8));
        when(interactions.findByUserIdOrderByUpdatedAtDesc(anyLong(), any(Pageable.class))).thenReturn(rated);
        when(interactions.findAllByUserId(USER)).thenReturn(rated);
        when(similarities.findAllByEventIds(anyCollection())).thenReturn(List.of(
                similarity(A, B, 0.9), similarity(A, C, 0.7), similarity(A, D, 0.6)));

        List<RecommendedEvent> result = service.getRecommendationsForUser(USER, 10);

        assertEquals(1, result.size());
        assertEquals(A, result.get(0).eventId());
        assertEquals(1.48 / 2.2, result.get(0).score(), 1e-9);
    }

    @Test
    void getRecommendationsForUser_neighborsCountLimitsPrediction() {
        service = new RecommendationService(interactions, similarities, new RecommendationProperties(10, 1));
        List<UserInteraction> rated = List.of(interaction(B, 0.8), interaction(C, 0.4));
        when(interactions.findByUserIdOrderByUpdatedAtDesc(anyLong(), any(Pageable.class))).thenReturn(rated);
        when(interactions.findAllByUserId(USER)).thenReturn(rated);
        when(similarities.findAllByEventIds(anyCollection())).thenReturn(List.of(
                similarity(A, B, 0.9), similarity(A, C, 0.7)));

        List<RecommendedEvent> result = service.getRecommendationsForUser(USER, 10);

        // Остаётся один ближайший сосед B, поэтому оценка равна его оценке
        assertEquals(0.8, result.get(0).score(), 1e-9);
    }

    @Test
    void getInteractionsCount_returnsZeroForEventsWithoutInteractions() {
        EventWeightSum sum = mock(EventWeightSum.class);
        when(sum.getEventId()).thenReturn(A);
        when(sum.getTotal()).thenReturn(2.2);
        when(interactions.sumWeightsByEventIds(anyCollection())).thenReturn(List.of(sum));

        List<RecommendedEvent> result = service.getInteractionsCount(List.of(A, B));

        assertEquals(List.of(new RecommendedEvent(A, 2.2), new RecommendedEvent(B, 0.0)), result);
    }

    private static EventSimilarity similarity(long eventA, long eventB, double score) {
        EventSimilarity similarity = new EventSimilarity();
        similarity.setEventA(Math.min(eventA, eventB));
        similarity.setEventB(Math.max(eventA, eventB));
        similarity.setScore(score);
        return similarity;
    }

    private static UserInteraction interaction(long eventId, double weight) {
        UserInteraction interaction = new UserInteraction();
        interaction.setUserId(USER);
        interaction.setEventId(eventId);
        interaction.setWeight(weight);
        return interaction;
    }
}
