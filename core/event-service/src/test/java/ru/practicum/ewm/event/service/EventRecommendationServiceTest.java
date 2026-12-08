package ru.practicum.ewm.event.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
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
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventRecommendationServiceTest {
    private static final long USER = 7;
    private static final long EVENT = 13;

    @Mock
    private EventRepository eventRepository;
    @Mock
    private EventEnricher eventEnricher;
    @Mock
    private RequestClient requestClient;
    @Mock
    private AnalyzerClient analyzerClient;
    @Mock
    private CollectorClient collectorClient;
    @InjectMocks
    private EventRecommendationService service;

    @Test
    void getRecommendations_keepsAnalyzerOrderAndSkipsUnpublishedEvents() {
        when(analyzerClient.getRecommendationsForUser(USER, 10))
                .thenReturn(Stream.of(proto(3), proto(1), proto(2)));
        Event first = event(1, EventState.PUBLISHED);
        Event second = event(2, EventState.PENDING);
        Event third = event(3, EventState.PUBLISHED);
        when(eventRepository.findAllById(List.of(3L, 1L, 2L))).thenReturn(List.of(first, second, third));
        List<EventShortDto> dtos = List.of(EventShortDto.builder().id(3L).build(), EventShortDto.builder().id(1L).build());
        when(eventEnricher.toShortDtos(List.of(third, first))).thenReturn(dtos);

        assertEquals(dtos, service.getRecommendations(USER, 10));
    }

    @Test
    void getRecommendations_withoutRecommendations_returnsEmptyList() {
        when(analyzerClient.getRecommendationsForUser(USER, 10)).thenReturn(Stream.empty());

        assertTrue(service.getRecommendations(USER, 10).isEmpty());
        verifyNoInteractions(eventRepository);
    }

    @Test
    void getRecommendations_analyzerUnavailable_throwsServiceUnavailable() {
        when(analyzerClient.getRecommendationsForUser(USER, 10))
                .thenThrow(new StatsClientException("analyzer is down", null));

        assertThrows(ServiceUnavailableException.class, () -> service.getRecommendations(USER, 10));
    }

    @Test
    void like_ofAttendedEvent_sendsLikeToCollector() {
        when(eventRepository.findByIdAndState(EVENT, EventState.PUBLISHED))
                .thenReturn(Optional.of(event(EVENT, EventState.PUBLISHED)));
        when(requestClient.hasConfirmedRequest(USER, EVENT)).thenReturn(true);

        service.like(USER, EVENT);

        verify(collectorClient).sendLike(USER, EVENT);
    }

    @Test
    void like_ofNotAttendedEvent_isBadRequestAndNothingIsSent() {
        when(eventRepository.findByIdAndState(EVENT, EventState.PUBLISHED))
                .thenReturn(Optional.of(event(EVENT, EventState.PUBLISHED)));
        when(requestClient.hasConfirmedRequest(USER, EVENT)).thenReturn(false);

        assertThrows(BadRequestException.class, () -> service.like(USER, EVENT));

        verify(collectorClient, never()).sendLike(USER, EVENT);
    }

    @Test
    void like_ofUnknownEvent_isNotFound() {
        when(eventRepository.findByIdAndState(EVENT, EventState.PUBLISHED)).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.like(USER, EVENT));

        verifyNoInteractions(requestClient, collectorClient);
    }

    @Test
    void like_collectorUnavailable_throwsServiceUnavailable() {
        when(eventRepository.findByIdAndState(EVENT, EventState.PUBLISHED))
                .thenReturn(Optional.of(event(EVENT, EventState.PUBLISHED)));
        when(requestClient.hasConfirmedRequest(USER, EVENT)).thenReturn(true);
        doThrow(new StatsClientException("collector is down", null)).when(collectorClient).sendLike(USER, EVENT);

        assertThrows(ServiceUnavailableException.class, () -> service.like(USER, EVENT));
    }

    private static RecommendedEventProto proto(long eventId) {
        return RecommendedEventProto.newBuilder().setEventId(eventId).setScore(0.5).build();
    }

    private static Event event(long id, EventState state) {
        return Event.builder().id(id).initiatorId(100L).state(state).build();
    }
}
