package ru.practicum.ewm.event.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClientException;
import ru.practicum.ewm.api.client.RatingClient;
import ru.practicum.ewm.api.client.RequestClient;
import ru.practicum.ewm.api.client.UserClient;
import ru.practicum.ewm.api.dto.user.UserShortDto;
import ru.practicum.ewm.event.dto.EventFullDto;
import ru.practicum.ewm.event.dto.EventShortDto;
import ru.practicum.ewm.event.mapper.EventMapper;
import ru.practicum.ewm.event.model.Event;
import ru.practicum.stats.client.StatsClient;
import ru.practicum.stats.client.StatsServerUnavailable;
import ru.practicum.stats.dto.ViewStats;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Дополняет события данными других сервисов: инициатор (user-service),
 * подтверждённые заявки (request-service), рейтинг (rating-service), просмотры (stats-server).
 *
 * <p>Для любого списка событий выполняется фиксированное число межсервисных запросов —
 * по одному пакетному запросу в каждый сервис, без проблемы N+1.
 * Если сервис недоступен, fallback Feign-клиента возвращает пустые данные и поле
 * получает значение по умолчанию (0, инициатор без имени).
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class EventEnricher {
    private static final LocalDateTime STATS_BEGIN = LocalDateTime.of(2000, 1, 1, 0, 0);
    private static final String STATS_APP = "ewm-main-service";
    private static final String EVENT_URI_PREFIX = "/events/";

    private final UserClient userClient;
    private final RequestClient requestClient;
    private final RatingClient ratingClient;
    private final StatsClient statsClient;

    public List<EventShortDto> toShortDtos(List<Event> events, boolean withViews) {
        if (events.isEmpty()) {
            return List.of();
        }
        return toShortDtos(events, getConfirmedRequests(events), withViews ? getViews(events) : Map.of());
    }

    /**
     * Вариант для случаев, когда заявки и просмотры уже загружены (например, для фильтрации).
     */
    public List<EventShortDto> toShortDtos(List<Event> events,
                                           Map<Long, Long> confirmedRequests,
                                           Map<Long, Long> views) {
        if (events.isEmpty()) {
            return List.of();
        }
        Map<Long, UserShortDto> initiators = getInitiators(events);
        Map<Long, Long> ratings = getRatings(events);
        return events.stream()
                .map(event -> EventMapper.toEventShortDto(
                        event,
                        initiator(initiators, event),
                        confirmedRequests.getOrDefault(event.getId(), 0L),
                        views.getOrDefault(event.getId(), 0L),
                        ratings.getOrDefault(event.getId(), 0L)))
                .toList();
    }

    public List<EventFullDto> toFullDtos(List<Event> events, boolean withViews) {
        if (events.isEmpty()) {
            return List.of();
        }
        Map<Long, UserShortDto> initiators = getInitiators(events);
        Map<Long, Long> confirmedRequests = getConfirmedRequests(events);
        Map<Long, Long> ratings = getRatings(events);
        Map<Long, Long> views = withViews ? getViews(events) : Map.of();
        return events.stream()
                .map(event -> EventMapper.toEventFullDto(
                        event,
                        initiator(initiators, event),
                        confirmedRequests.getOrDefault(event.getId(), 0L),
                        views.getOrDefault(event.getId(), 0L),
                        ratings.getOrDefault(event.getId(), 0L)))
                .toList();
    }

    public EventFullDto toFullDto(Event event, boolean withViews) {
        return toFullDtos(List.of(event), withViews).getFirst();
    }

    public Map<Long, Long> getConfirmedRequests(Collection<Event> events) {
        if (events.isEmpty()) {
            return Map.of();
        }
        return requestClient.getConfirmedCounts(ids(events));
    }

    /**
     * Уникальные просмотры событий из stats-server одним запросом.
     */
    public Map<Long, Long> getViews(Collection<Event> events) {
        if (events.isEmpty()) {
            return Map.of();
        }
        try {
            List<String> uris = events.stream()
                    .map(event -> EVENT_URI_PREFIX + event.getId())
                    .toList();
            List<ViewStats> stats = statsClient.getStats(STATS_BEGIN, LocalDateTime.now().plusSeconds(1), uris, true);
            return toViews(stats);
        } catch (RestClientException | StatsServerUnavailable exception) {
            log.warn("Stats-server is unavailable, views = 0", exception);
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

    private Map<Long, Long> getRatings(Collection<Event> events) {
        return ratingClient.getRatings(ids(events));
    }

    private UserShortDto initiator(Map<Long, UserShortDto> initiators, Event event) {
        UserShortDto initiator = initiators.get(event.getInitiatorId());
        // user-service недоступен: отдаём хотя бы id инициатора
        return initiator != null ? initiator : new UserShortDto(event.getInitiatorId(), null);
    }

    private Map<Long, Long> toViews(List<ViewStats> stats) {
        Map<Long, Long> result = new HashMap<>();
        for (ViewStats stat : stats) {
            if (!STATS_APP.equals(stat.getApp())
                    || stat.getUri() == null
                    || !stat.getUri().startsWith(EVENT_URI_PREFIX)) {
                continue;
            }
            try {
                long eventId = Long.parseLong(stat.getUri().substring(EVENT_URI_PREFIX.length()));
                result.put(eventId, stat.getHits());
            } catch (NumberFormatException ignored) {
                // Статистика по посторонним URI игнорируется
            }
        }
        return result;
    }

    private static List<Long> ids(Collection<Event> events) {
        return events.stream()
                .map(Event::getId)
                .toList();
    }
}
