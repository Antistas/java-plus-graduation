package ru.practicum.ewm.event.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.practicum.ewm.api.client.RequestClient;
import ru.practicum.ewm.api.client.UserClient;
import ru.practicum.ewm.api.dto.user.UserShortDto;
import ru.practicum.ewm.event.dto.EventFullDto;
import ru.practicum.ewm.event.dto.EventShortDto;
import ru.practicum.ewm.event.model.Event;
import ru.practicum.stats.client.grpc.AnalyzerClient;
import ru.practicum.stats.client.grpc.StatsClientException;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventEnricherTest {
    @Mock
    private UserClient userClient;
    @Mock
    private RequestClient requestClient;
    @Mock
    private AnalyzerClient analyzerClient;
    @InjectMocks
    private EventEnricher eventEnricher;

    @Test
    void pageOfEventsShouldBeEnrichedWithOneCallPerService() {
        List<Event> events = List.of(event(1L, 10L), event(2L, 10L), event(3L, 11L));
        when(userClient.getUsers(List.of(10L, 11L)))
                .thenReturn(List.of(new UserShortDto(10L, "Anna"), new UserShortDto(11L, "Ivan")));
        when(requestClient.getConfirmedCounts(List.of(1L, 2L, 3L))).thenReturn(Map.of(1L, 4L));
        when(analyzerClient.getRatings(List.of(1L, 2L, 3L))).thenReturn(Map.of(2L, 2.2));

        List<EventShortDto> result = eventEnricher.toShortDtos(events);

        assertEquals("Anna", result.get(0).getInitiator().getName());
        assertEquals(4L, result.get(0).getConfirmedRequests());
        assertEquals(2.2, result.get(1).getRating());
        assertEquals(0L, result.get(2).getConfirmedRequests());
        assertEquals(0.0, result.get(2).getRating());
        verify(userClient, times(1)).getUsers(anyList());
        verify(requestClient, times(1)).getConfirmedCounts(anyList());
        verify(analyzerClient, times(1)).getRatings(anyCollection());
    }

    @Test
    void unavailableServicesShouldGiveDefaultValues() {
        // Так ведут себя fallback-и Feign-клиентов и обработка ошибок Analyzer, когда сервисы остановлены
        when(userClient.getUsers(anyList())).thenReturn(List.of());
        when(requestClient.getConfirmedCounts(anyList())).thenReturn(Map.of());
        when(analyzerClient.getRatings(anyCollection()))
                .thenThrow(new StatsClientException("analyzer is down", null));

        EventFullDto result = eventEnricher.toFullDto(event(1L, 10L));

        assertEquals(10L, result.getInitiator().getId());
        assertNull(result.getInitiator().getName());
        assertEquals(0L, result.getConfirmedRequests());
        assertEquals(0.0, result.getRating());
    }

    private Event event(long id, long initiatorId) {
        return Event.builder()
                .id(id)
                .initiatorId(initiatorId)
                .participantLimit(0)
                .build();
    }
}
