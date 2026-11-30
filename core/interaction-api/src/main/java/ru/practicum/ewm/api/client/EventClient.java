package ru.practicum.ewm.api.client;

import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import ru.practicum.ewm.api.client.fallback.EventClientFallbackFactory;
import ru.practicum.ewm.api.dto.event.EventInternalDto;

/**
 * Внутренний API event-service.
 */
@FeignClient(name = "event-service", contextId = "eventClient", fallbackFactory = EventClientFallbackFactory.class)
public interface EventClient {

    /**
     * Событие по id в любом статусе; 404, если его нет.
     */
    @GetMapping("/internal/events/{eventId}")
    EventInternalDto getEvent(@PathVariable("eventId") Long eventId);
}
