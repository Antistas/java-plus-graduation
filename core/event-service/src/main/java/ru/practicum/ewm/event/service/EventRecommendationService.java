package ru.practicum.ewm.event.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.ewm.api.client.RequestClient;
import ru.practicum.ewm.api.dto.event.EventState;
import ru.practicum.ewm.api.exception.BadRequestException;
import ru.practicum.ewm.api.exception.NotFoundException;
import ru.practicum.ewm.api.exception.ServiceUnavailableException;
import ru.practicum.ewm.event.dto.EventShortDto;
import ru.practicum.ewm.event.model.Event;
import ru.practicum.ewm.event.repository.EventRepository;
import ru.practicum.ewm.stats.proto.RecommendedEventProto;
import ru.practicum.stats.client.grpc.AnalyzerClient;
import ru.practicum.stats.client.grpc.CollectorClient;
import ru.practicum.stats.client.grpc.StatsClientException;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Рекомендации событий пользователю и лайки событий.
 */
@Slf4j
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EventRecommendationService {
    private final EventRepository eventRepository;
    private final EventEnricher eventEnricher;
    private final RequestClient requestClient;
    private final AnalyzerClient analyzerClient;
    private final CollectorClient collectorClient;

    /**
     * Опубликованные события, которые больше всего подходят пользователю, от лучшего к худшему.
     * Если истории взаимодействий у пользователя нет, список пуст.
     */
    public List<EventShortDto> getRecommendations(long userId, int maxResults) {
        List<Long> eventIds;
        try {
            eventIds = analyzerClient.getRecommendationsForUser(userId, maxResults)
                    .map(RecommendedEventProto::getEventId)
                    .toList();
        } catch (StatsClientException exception) {
            throw new ServiceUnavailableException("Recommendations are temporarily unavailable", exception);
        }
        if (eventIds.isEmpty()) {
            return List.of();
        }

        Map<Long, Event> events = eventRepository.findAllById(eventIds).stream()
                .filter(event -> event.getState() == EventState.PUBLISHED)
                .collect(Collectors.toMap(Event::getId, Function.identity()));
        // Порядок рекомендаций сохраняется: рекомендация могла устареть, если событие уже не опубликовано
        List<Event> ordered = eventIds.stream()
                .map(events::get)
                .filter(Objects::nonNull)
                .toList();
        return eventEnricher.toShortDtos(ordered);
    }

    /**
     * Лайк событию. Лайкнуть можно только событие, участие в котором подтверждено.
     */
    public void like(long userId, long eventId) {
        eventRepository.findByIdAndState(eventId, EventState.PUBLISHED)
                .orElseThrow(() -> new NotFoundException("Event id=" + eventId + " was not found"));

        if (!requestClient.hasConfirmedRequest(userId, eventId)) {
            throw new BadRequestException("User id=" + userId + " has not attended event id=" + eventId
                    + " and cannot like it");
        }

        try {
            collectorClient.sendLike(userId, eventId);
        } catch (StatsClientException exception) {
            throw new ServiceUnavailableException("Like cannot be saved right now", exception);
        }
        log.info("User {} liked event {}", userId, eventId);
    }
}
