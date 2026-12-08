package ru.practicum.ewm.stats.analyzer.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import ru.practicum.ewm.stats.analyzer.repository.EventSimilarityRepository;
import ru.practicum.ewm.stats.analyzer.repository.UserInteractionRepository;
import ru.practicum.ewm.stats.avro.EventSimilarityAvro;
import ru.practicum.ewm.stats.avro.UserActionAvro;
import ru.practicum.ewm.stats.weights.ActionWeights;

/**
 * Сохраняет данные из Kafka в базу. Обе операции идемпотентны: при повторной
 * обработке сообщения (например, после перезапуска) данные не искажаются.
 */
@Service
@RequiredArgsConstructor
public class StatsStorageService {
    private final UserInteractionRepository interactionRepository;
    private final EventSimilarityRepository similarityRepository;

    public void saveUserAction(UserActionAvro action) {
        interactionRepository.upsert(
                action.getUserId(),
                action.getEventId(),
                ActionWeights.of(action.getActionType()),
                action.getTimestamp());
    }

    public void saveSimilarity(EventSimilarityAvro similarity) {
        similarityRepository.upsert(
                similarity.getEventA(),
                similarity.getEventB(),
                similarity.getScore(),
                similarity.getTimestamp());
    }
}
