package ru.practicum.ewm.stats.analyzer.service;

import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.ewm.stats.analyzer.config.RecommendationProperties;
import ru.practicum.ewm.stats.analyzer.model.EventSimilarity;
import ru.practicum.ewm.stats.analyzer.model.UserInteraction;
import ru.practicum.ewm.stats.analyzer.repository.EventSimilarityRepository;
import ru.practicum.ewm.stats.analyzer.repository.EventWeightSum;
import ru.practicum.ewm.stats.analyzer.repository.UserInteractionRepository;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Рекомендации мероприятий на основе сходства мероприятий и истории взаимодействий пользователя.
 */
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class RecommendationService {
    private final UserInteractionRepository interactionRepository;
    private final EventSimilarityRepository similarityRepository;
    private final RecommendationProperties properties;

    /**
     * Мероприятия, похожие на указанное, с которыми пользователь ещё не взаимодействовал.
     * Результат отсортирован по убыванию коэффициента сходства.
     */
    public List<RecommendedEvent> getSimilarEvents(long eventId, long userId, int maxResults) {
        if (maxResults <= 0) {
            return List.of();
        }
        Map<Long, Double> similarities = new HashMap<>();
        for (EventSimilarity similarity : similarityRepository.findAllByEventIds(List.of(eventId))) {
            similarities.put(otherEvent(similarity, eventId), similarity.getScore());
        }
        if (similarities.isEmpty()) {
            return List.of();
        }

        Set<Long> seen = interactionRepository.findByUserIdAndEventIdIn(userId, similarities.keySet()).stream()
                .map(UserInteraction::getEventId)
                .collect(Collectors.toSet());

        return similarities.entrySet().stream()
                .filter(entry -> !seen.contains(entry.getKey()))
                .map(entry -> new RecommendedEvent(entry.getKey(), entry.getValue()))
                .sorted(Comparator.comparingDouble(RecommendedEvent::score).reversed())
                .limit(maxResults)
                .toList();
    }

    /**
     * Рекомендации для пользователя: мероприятия, похожие на недавно просмотренные,
     * с предсказанной оценкой. Результат отсортирован по убыванию оценки.
     */
    public List<RecommendedEvent> getRecommendationsForUser(long userId, int maxResults) {
        if (maxResults <= 0) {
            return List.of();
        }
        List<UserInteraction> recent = interactionRepository.findByUserIdOrderByUpdatedAtDesc(
                userId, PageRequest.of(0, properties.recentInteractionsLimit()));
        if (recent.isEmpty()) {
            return List.of();
        }

        Map<Long, Double> ratings = interactionRepository.findAllByUserId(userId).stream()
                .collect(Collectors.toMap(UserInteraction::getEventId, UserInteraction::getWeight));
        Set<Long> recentIds = recent.stream()
                .map(UserInteraction::getEventId)
                .collect(Collectors.toCollection(LinkedHashSet::new));

        List<Long> candidates = findCandidates(recentIds, ratings.keySet(), maxResults);
        if (candidates.isEmpty()) {
            return List.of();
        }
        return predictRatings(candidates, ratings).stream()
                .sorted(Comparator.comparingDouble(RecommendedEvent::score).reversed())
                .toList();
    }

    /**
     * Сумма весов взаимодействий пользователей по каждому из мероприятий.
     * Для мероприятий без взаимодействий возвращается 0.
     */
    public List<RecommendedEvent> getInteractionsCount(List<Long> eventIds) {
        if (eventIds.isEmpty()) {
            return List.of();
        }
        Set<Long> uniqueIds = new LinkedHashSet<>(eventIds);
        Map<Long, Double> sums = interactionRepository.sumWeightsByEventIds(uniqueIds).stream()
                .collect(Collectors.toMap(EventWeightSum::getEventId, EventWeightSum::getTotal));
        return uniqueIds.stream()
                .map(eventId -> new RecommendedEvent(eventId, sums.getOrDefault(eventId, 0.0)))
                .toList();
    }

    /**
     * Мероприятия, похожие на недавно просмотренные, но не просмотренные пользователем.
     * Для каждого берётся наибольшее сходство с недавними; возвращаются maxResults самых похожих.
     */
    private List<Long> findCandidates(Set<Long> recentIds, Set<Long> seenIds, int maxResults) {
        Map<Long, Double> candidates = new HashMap<>();
        for (EventSimilarity similarity : similarityRepository.findAllByEventIds(recentIds)) {
            long a = similarity.getEventA();
            long b = similarity.getEventB();
            if (recentIds.contains(a) && !seenIds.contains(b)) {
                candidates.merge(b, similarity.getScore(), Math::max);
            }
            if (recentIds.contains(b) && !seenIds.contains(a)) {
                candidates.merge(a, similarity.getScore(), Math::max);
            }
        }
        return candidates.entrySet().stream()
                .sorted(Map.Entry.<Long, Double>comparingByValue().reversed())
                .limit(maxResults)
                .map(Map.Entry::getKey)
                .toList();
    }

    /**
     * Предсказанная оценка кандидата — среднее оценок пользователя для K самых похожих
     * на кандидата просмотренных мероприятий, взвешенное коэффициентами сходства:
     * сумма(сходство * оценка) / сумма(сходство).
     */
    private List<RecommendedEvent> predictRatings(List<Long> candidates, Map<Long, Double> ratings) {
        Set<Long> candidateSet = new HashSet<>(candidates);
        Map<Long, List<Neighbor>> neighbors = candidates.stream()
                .collect(Collectors.toMap(Function.identity(), id -> new ArrayList<>()));

        for (EventSimilarity similarity : similarityRepository.findAllByEventIds(candidates)) {
            long a = similarity.getEventA();
            long b = similarity.getEventB();
            if (candidateSet.contains(a) && ratings.containsKey(b)) {
                neighbors.get(a).add(new Neighbor(similarity.getScore(), ratings.get(b)));
            }
            if (candidateSet.contains(b) && ratings.containsKey(a)) {
                neighbors.get(b).add(new Neighbor(similarity.getScore(), ratings.get(a)));
            }
        }

        List<RecommendedEvent> result = new ArrayList<>();
        for (Map.Entry<Long, List<Neighbor>> entry : neighbors.entrySet()) {
            List<Neighbor> nearest = entry.getValue().stream()
                    .sorted(Comparator.comparingDouble(Neighbor::similarity).reversed())
                    .limit(properties.neighborsCount())
                    .toList();
            double weightedSum = nearest.stream().mapToDouble(n -> n.similarity() * n.rating()).sum();
            double similaritySum = nearest.stream().mapToDouble(Neighbor::similarity).sum();
            if (similaritySum > 0) {
                result.add(new RecommendedEvent(entry.getKey(), weightedSum / similaritySum));
            }
        }
        return result;
    }

    private static long otherEvent(EventSimilarity similarity, long eventId) {
        return similarity.getEventA() == eventId ? similarity.getEventB() : similarity.getEventA();
    }

    private record Neighbor(double similarity, double rating) {
    }
}
