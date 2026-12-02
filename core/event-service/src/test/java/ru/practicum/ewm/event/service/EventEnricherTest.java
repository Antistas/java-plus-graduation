package ru.practicum.ewm.event.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.practicum.ewm.api.client.RatingClient;
import ru.practicum.ewm.api.client.RequestClient;
import ru.practicum.ewm.api.client.UserClient;
import ru.practicum.ewm.api.dto.user.UserShortDto;
import ru.practicum.ewm.event.dto.EventFullDto;
import ru.practicum.ewm.event.dto.EventShortDto;
import ru.practicum.ewm.event.model.Event;
import ru.practicum.stats.client.StatsClient;
import ru.practicum.stats.client.StatsServerUnavailable;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventEnricherTest {
    @Mock
    private UserClient userClient;
    @Mock
    private RequestClient requestClient;
    @Mock
    private RatingClient ratingClient;
    @Mock
    private StatsClient statsClient;
    @InjectMocks
    private EventEnricher eventEnricher;

    @Test
    void pageOfEventsShouldBeEnrichedWithOneCallPerService() {
        List<Event> events = List.of(event(1L, 10L), event(2L, 10L), event(3L, 11L));
        when(userClient.getUsers(List.of(10L, 11L)))
                .thenReturn(List.of(new UserShortDto(10L, "Anna"), new UserShortDto(11L, "Ivan")));
        when(requestClient.getConfirmedCounts(List.of(1L, 2L, 3L))).thenReturn(Map.of(1L, 4L));
        when(ratingClient.getRatings(List.of(1L, 2L, 3L))).thenReturn(Map.of(2L, -1L));

        List<EventShortDto> result = eventEnricher.toShortDtos(events, false);

        assertEquals("Anna", result.get(0).getInitiator().getName());
        assertEquals(4L, result.get(0).getConfirmedRequests());
        assertEquals(-1L, result.get(1).getRating());
        assertEquals(0L, result.get(2).getConfirmedRequests());
        verify(userClient, times(1)).getUsers(anyList());
        verify(requestClient, times(1)).getConfirmedCounts(anyList());
        verify(ratingClient, times(1)).getRatings(anyList());
        verifyNoInteractions(statsClient);
    }

    @Test
    void unavailableServicesShouldGiveDefaultValues() {
        // Так ведут себя fallback-и Feign-клиентов, когда сервисы остановлены
        when(userClient.getUsers(anyList())).thenReturn(List.of());
        when(requestClient.getConfirmedCounts(anyList())).thenReturn(Map.of());
        when(ratingClient.getRatings(anyList())).thenReturn(Map.of());
        when(statsClient.getStats(any(), any(), anyList(), anyBoolean()))
                .thenThrow(new StatsServerUnavailable("stats-server is down", null));

        EventFullDto result = eventEnricher.toFullDto(event(1L, 10L), true);

        assertEquals(10L, result.getInitiator().getId());
        assertNull(result.getInitiator().getName());
        assertEquals(0L, result.getConfirmedRequests());
        assertEquals(0L, result.getViews());
        assertEquals(0L, result.getRating());
    }

    private Event event(long id, long initiatorId) {
        return Event.builder()
                .id(id)
                .initiatorId(initiatorId)
                .participantLimit(0)
                .build();
    }
}
