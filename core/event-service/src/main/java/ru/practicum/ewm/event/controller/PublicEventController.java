package ru.practicum.ewm.event.controller;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import ru.practicum.ewm.event.dto.EventFullDto;
import ru.practicum.ewm.event.dto.EventShortDto;
import ru.practicum.ewm.event.service.EventRecommendationService;
import ru.practicum.ewm.event.service.PublicEventService;
import ru.practicum.stats.client.grpc.CollectorClient;
import ru.practicum.stats.client.grpc.StatsClientException;

import java.util.List;

@RestController
@RequestMapping("/events")
@RequiredArgsConstructor
@Validated
@Slf4j
public class PublicEventController {
    private static final String USER_ID_HEADER = "X-EWM-USER-ID";

    private final PublicEventService eventService;
    private final EventRecommendationService recommendationService;
    private final CollectorClient collectorClient;

    @GetMapping
    public List<EventShortDto> getEvents(
            @RequestParam(required = false) String text,
            @RequestParam(required = false) List<Long> categories,
            @RequestParam(required = false) Boolean paid,
            @RequestParam(required = false) String rangeStart,
            @RequestParam(required = false) String rangeEnd,
            @RequestParam(defaultValue = "false") boolean onlyAvailable,
            @RequestParam(required = false) String sort,
            @RequestParam(defaultValue = "0") @Min(0) int from,
            @RequestParam(defaultValue = "10") @Min(1) int size) {
        log.info("EWM: GET /events | text={}, categories={}, paid={}, rangeStart={}, rangeEnd={}, " +
                        "onlyAvailable={}, sort={}, from={}, size={}",
                text, categories, paid, rangeStart, rangeEnd, onlyAvailable, sort, from, size);
        return eventService.getEvents(
                text,
                categories,
                paid,
                rangeStart,
                rangeEnd,
                onlyAvailable,
                sort,
                from,
                size
        );
    }

    /**
     * Рекомендации событий для пользователя из заголовка X-EWM-USER-ID.
     */
    @GetMapping("/recommendations")
    public List<EventShortDto> getRecommendations(
            @RequestHeader(USER_ID_HEADER) @Positive long userId,
            @RequestParam(defaultValue = "10") @Min(1) int maxResults) {
        log.info("EWM: GET /events/recommendations | userId={}, maxResults={}", userId, maxResults);
        return recommendationService.getRecommendations(userId, maxResults);
    }

    /**
     * Просмотр события пользователем из заголовка X-EWM-USER-ID учитывается в рекомендациях.
     */
    @GetMapping("/{id}")
    public EventFullDto getEvent(@PathVariable Long id,
                                 @RequestHeader(USER_ID_HEADER) @Positive long userId) {
        log.info("EWM: GET /events/{} | userId={}", id, userId);
        EventFullDto event = eventService.getEvent(id);
        sendView(userId, id);
        return event;
    }

    /**
     * Лайк события. Лайкнуть можно только событие, которое пользователь посетил.
     */
    @PutMapping("/{eventId}/like")
    public void likeEvent(@PathVariable @Positive long eventId,
                          @RequestHeader(USER_ID_HEADER) @Positive long userId) {
        log.info("EWM: PUT /events/{}/like | userId={}", eventId, userId);
        recommendationService.like(userId, eventId);
    }

    /**
     * Недоступность Collector не должна мешать просмотру события: ошибка только логируется.
     */
    private void sendView(long userId, long eventId) {
        try {
            collectorClient.sendView(userId, eventId);
        } catch (StatsClientException exception) {
            log.warn("Unable to send view of event {} by user {} to collector: {}",
                    eventId, userId, exception.toString());
        }
    }
}
