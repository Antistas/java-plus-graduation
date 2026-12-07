package ru.practicum.ewm.event.service;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.ewm.api.dto.event.EventInternalDto;
import ru.practicum.ewm.api.exception.NotFoundException;
import ru.practicum.ewm.event.mapper.EventMapper;
import ru.practicum.ewm.event.repository.EventRepository;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InternalEventService {
    private final EventRepository eventRepository;

    public EventInternalDto getEvent(long eventId) {
        return eventRepository.findById(eventId)
                .map(EventMapper::toEventInternalDto)
                .orElseThrow(() -> new NotFoundException("Event with id=" + eventId + " was not found"));
    }
}
