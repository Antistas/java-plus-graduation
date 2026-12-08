package ru.practicum.ewm.event.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;
import ru.practicum.ewm.api.dto.event.EventState;
import ru.practicum.ewm.api.exception.BadRequestException;
import ru.practicum.ewm.event.model.Event;
import ru.practicum.ewm.event.repository.EventRepository;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PublicEventServiceTest {
    @Mock
    private EventRepository eventRepository;
    @Mock
    private EventEnricher eventEnricher;
    @InjectMocks
    private PublicEventService eventService;

    @Test
    void onlyAvailableShouldFilterFullEventsAndPageInMemory() {
        Event unlimited = event(1L, 0);
        Event full = event(2L, 2);
        Event free = event(3L, 5);
        when(eventRepository.findPublicEvents(eq(EventState.PUBLISHED), anyString(), anyBoolean(), anyList(),
                anyBoolean(), anyBoolean(), anyBoolean(), any(), any(), any(Pageable.class)))
                .thenReturn(List.of(unlimited, full, free));
        Map<Long, Long> confirmed = Map.of(2L, 2L, 3L, 1L);
        when(eventEnricher.getConfirmedRequests(List.of(unlimited, full, free))).thenReturn(confirmed);
        when(eventEnricher.getRatings(List.of(free))).thenReturn(Map.of());

        eventService.getEvents(null, null, null, null, null, true, null, 1, 10);

        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(eventRepository).findPublicEvents(any(), anyString(), anyBoolean(), anyList(), anyBoolean(),
                anyBoolean(), anyBoolean(), any(), any(), pageable.capture());
        assertTrue(pageable.getValue().isUnpaged());
        // Событие 2 заполнено и отфильтровано, from=1 пропускает событие 1
        verify(eventEnricher).toShortDtos(List.of(free), confirmed, Map.of());
    }

    @Test
    void sortByRatingShouldOrderByRatingDescending() {
        Event first = event(1L, 0);
        Event second = event(2L, 0);
        when(eventRepository.findPublicEvents(eq(EventState.PUBLISHED), anyString(), anyBoolean(), anyList(),
                anyBoolean(), anyBoolean(), anyBoolean(), any(), any(), any(Pageable.class)))
                .thenReturn(List.of(first, second));
        when(eventEnricher.getConfirmedRequests(List.of(first, second))).thenReturn(Map.of());
        Map<Long, Double> ratings = Map.of(1L, 1.0, 2L, 7.5);
        when(eventEnricher.getRatings(List.of(first, second))).thenReturn(ratings);

        eventService.getEvents(null, null, null, null, null, false, "RATING", 0, 10);

        verify(eventEnricher).toShortDtos(List.of(second, first), Map.of(), ratings);
    }

    @Test
    void sortByViewsFromApiSpecificationShouldAlsoOrderByRating() {
        Event first = event(1L, 0);
        Event second = event(2L, 0);
        when(eventRepository.findPublicEvents(eq(EventState.PUBLISHED), anyString(), anyBoolean(), anyList(),
                anyBoolean(), anyBoolean(), anyBoolean(), any(), any(), any(Pageable.class)))
                .thenReturn(List.of(first, second));
        when(eventEnricher.getConfirmedRequests(List.of(first, second))).thenReturn(Map.of());
        Map<Long, Double> ratings = Map.of(1L, 1.0, 2L, 7.5);
        when(eventEnricher.getRatings(List.of(first, second))).thenReturn(ratings);

        eventService.getEvents(null, null, null, null, null, false, "VIEWS", 0, 10);

        verify(eventEnricher).toShortDtos(List.of(second, first), Map.of(), ratings);
    }

    @Test
    void wrongRangeShouldCauseBadRequest() {
        assertThrows(BadRequestException.class, () -> eventService.getEvents(
                null, null, null, "2099-12-31", "2099-01-01", false, null, 0, 10));
    }

    @Test
    void unknownSortShouldCauseBadRequest() {
        BadRequestException exception = assertThrows(BadRequestException.class, () -> eventService.getEvents(
                null, null, null, null, null, false, "UNKNOWN", 0, 10));
        assertEquals("Unknown sort value: UNKNOWN", exception.getMessage());
    }

    private Event event(long id, int participantLimit) {
        return Event.builder()
                .id(id)
                .initiatorId(100L)
                .participantLimit(participantLimit)
                .state(EventState.PUBLISHED)
                .build();
    }
}
