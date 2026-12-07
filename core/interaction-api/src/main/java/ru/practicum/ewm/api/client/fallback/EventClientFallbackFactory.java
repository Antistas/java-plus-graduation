package ru.practicum.ewm.api.client.fallback;

import org.springframework.cloud.openfeign.FallbackFactory;
import org.springframework.stereotype.Component;
import ru.practicum.ewm.api.client.EventClient;
import ru.practicum.ewm.api.dto.event.EventInternalDto;

@Component
public class EventClientFallbackFactory implements FallbackFactory<EventClient> {

    @Override
    public EventClient create(Throwable cause) {
        return new EventClient() {
            @Override
            public EventInternalDto getEvent(Long eventId) {
                // Без данных о событии нельзя ни подать заявку, ни поставить оценку
                throw FallbackSupport.unavailable("event-service", cause);
            }
        };
    }
}
