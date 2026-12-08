package ru.practicum.ewm.event.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import ru.practicum.ewm.api.client.RequestClient;
import ru.practicum.ewm.api.client.UserClient;
import ru.practicum.ewm.api.dto.user.UserShortDto;
import ru.practicum.ewm.event.dto.EventFullDto;
import ru.practicum.ewm.event.dto.EventShortDto;
import ru.practicum.ewm.event.mapper.EventMapper;
import ru.practicum.ewm.event.model.Event;
import ru.practicum.stats.client.grpc.AnalyzerClient;
import ru.practicum.stats.client.grpc.StatsClientException;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Дополняет события данными других сервисов: инициатор (user-service),
 * подтверждённые заявки (request-service), рейтинг (Analyzer).
 *
 * <p>Для любого списка событий выполняется фиксированное число межсервисных запросов —
 * по одному пакетному запросу в каждый сервис, без проблемы N+1.
 * Если сервис недоступен, поле получает значение по умолчанию (0, инициатор без имени).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EventEnricher {
    private final UserClient userClient;
    private final RequestClient requestClient;
    private final AnalyzerClient analyzerClient;

    public List<EventShortDto> toShortDtos(List<Event> events) {
        if (events.isEmpty()) {
            return List.of();
        }
        return toShortDtos(events, getConfirmedRequests(events), getRatings(events));
    }

    /**
     * Вариант для случаев, когда заявки и рейтинги уже загружены (например, для фильтрации и сортировки).
     */
    public List<EventShortDto> toShortDtos(List<Event> events,
                                           Map<Long, Long> confirmedRequests,
                                           Map<Long, Double> ratings) {
        if (events.isEmpty()) {
            return List.of();
        }
        Map<Long, UserShortDto> initiators = getInitiators(events);
        return events.stream()
                .map(event -> EventMapper.toEventShortDto(
                        event,
                        initiator(initiators, event),
                        confirmedRequests.getOrDefault(event.getId(), 0L),
                        ratings.getOrDefault(event.getId(), 0.0)))
                .toList();
    }

    public List<EventFullDto> toFullDtos(List<Event> events) {
        if (events.isEmpty()) {
            return List.of();
        }
        Map<Long, UserShortDto> initiators = getInitiators(events);
        Map<Long, Long> confirmedRequests = getConfirmedRequests(events);
        Map<Long, Double> ratings = getRatings(events);
        return events.stream()
                .map(event -> EventMapper.toEventFullDto(
                        event,
                        initiator(initiators, event),
                        confirmedRequests.getOrDefault(event.getId(), 0L),
                        ratings.getOrDefault(event.getId(), 0.0)))
                .toList();
    }

    public EventFullDto toFullDto(Event event) {
        return toFullDtos(List.of(event)).getFirst();
    }

    public Map<Long, Long> getConfirmedRequests(Collection<Event> events) {
        if (events.isEmpty()) {
            return Map.of();
        }
        return requestClient.getConfirmedCounts(ids(events));
    }

    /**
     * Рейтинг событий (сумма весов взаимодействий пользователей) из Analyzer одним запросом.
     * Если Analyzer недоступен, рейтинг считается нулевым.
     */
    public Map<Long, Double> getRatings(Collection<Event> events) {
        if (events.isEmpty()) {
            return Map.of();
        }
        try {
            return analyzerClient.getRatings(ids(events));
        } catch (StatsClientException exception) {
            log.warn("Analyzer is unavailable, rating = 0: {}", exception.toString());
            return Map.of();
        }
    }

    private Map<Long, UserShortDto> getInitiators(Collection<Event> events) {
        List<Long> userIds = events.stream()
                .map(Event::getInitiatorId)
                .distinct()
                .toList();
        return userClient.getUsers(userIds).stream()
                .collect(Collectors.toMap(UserShortDto::getId, Function.identity(), (first, second) -> first));
    }

    private UserShortDto initiator(Map<Long, UserShortDto> initiators, Event event) {
        UserShortDto initiator = initiators.get(event.getInitiatorId());
        // user-service недоступен: отдаём хотя бы id инициатора
        return initiator != null ? initiator : new UserShortDto(event.getInitiatorId(), null);
    }

    private static List<Long> ids(Collection<Event> events) {
        return events.stream()
                .map(Event::getId)
                .toList();
    }
}
