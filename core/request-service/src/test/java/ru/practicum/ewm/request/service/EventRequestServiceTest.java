package ru.practicum.ewm.request.service;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import ru.practicum.ewm.api.dto.event.EventInternalDto;
import ru.practicum.ewm.api.dto.event.EventState;
import ru.practicum.ewm.api.exception.ConflictException;
import ru.practicum.ewm.api.exception.NotFoundException;
import ru.practicum.ewm.request.dto.EventRequestStatusUpdateRequest;
import ru.practicum.ewm.request.dto.EventRequestStatusUpdateResult;
import ru.practicum.ewm.request.model.ParticipationRequest;
import ru.practicum.ewm.request.model.RequestStatus;
import ru.practicum.ewm.request.repository.EventRequestsCount;
import ru.practicum.ewm.request.repository.ParticipationRequestRepository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EventRequestServiceTest {
    private static final long OWNER_ID = 1L;
    private static final long EVENT_ID = 10L;

    @Mock
    private ParticipationRequestRepository requestRepository;
    @Mock
    private ExternalChecks externalChecks;
    @InjectMocks
    private EventRequestService requestService;

    @Test
    void confirmShouldRejectRestWhenLimitReached() {
        mockEvent(2);
        ParticipationRequest first = pending(100L);
        ParticipationRequest second = pending(101L);
        ParticipationRequest other = pending(102L);
        when(requestRepository.findAllByEventIdAndIdIn(EVENT_ID, Set.of(100L, 101L)))
                .thenReturn(List.of(first, second));
        when(requestRepository.countByEventIdAndStatus(EVENT_ID, RequestStatus.CONFIRMED)).thenReturn(0L);
        when(requestRepository.findAllByEventIdAndStatus(EVENT_ID, RequestStatus.PENDING))
                .thenReturn(List.of(first, second, other));

        EventRequestStatusUpdateResult result = requestService.changeRequestStatus(
                OWNER_ID, EVENT_ID, new EventRequestStatusUpdateRequest(List.of(100L, 101L), "CONFIRMED"));

        assertEquals(2, result.getConfirmedRequests().size());
        assertEquals(0, result.getRejectedRequests().size());
        // Лимит исчерпан: оставшаяся ожидающая заявка отклонена автоматически
        assertEquals(RequestStatus.REJECTED, other.getStatus());
    }

    @Test
    void confirmShouldFailWhenLimitAlreadyReached() {
        mockEvent(1);
        when(requestRepository.findAllByEventIdAndIdIn(EVENT_ID, Set.of(100L))).thenReturn(List.of(pending(100L)));
        when(requestRepository.countByEventIdAndStatus(EVENT_ID, RequestStatus.CONFIRMED)).thenReturn(1L);

        assertThrows(ConflictException.class, () -> requestService.changeRequestStatus(
                OWNER_ID, EVENT_ID, new EventRequestStatusUpdateRequest(List.of(100L), "CONFIRMED")));
    }

    @Test
    void rejectShouldWorkEvenWhenLimitReached() {
        mockEvent(1);
        ParticipationRequest request = pending(100L);
        when(requestRepository.findAllByEventIdAndIdIn(EVENT_ID, Set.of(100L))).thenReturn(List.of(request));

        EventRequestStatusUpdateResult result = requestService.changeRequestStatus(
                OWNER_ID, EVENT_ID, new EventRequestStatusUpdateRequest(List.of(100L), "REJECTED"));

        assertEquals(1, result.getRejectedRequests().size());
        assertEquals(RequestStatus.REJECTED, request.getStatus());
        verify(requestRepository, never()).countByEventIdAndStatus(anyLong(), eq(RequestStatus.CONFIRMED));
    }

    @Test
    void requestsOfAnotherEventShouldNotBeChanged() {
        mockEvent(0);
        // Заявка 200 относится к другому событию и поэтому не найдена среди заявок этого события
        when(requestRepository.findAllByEventIdAndIdIn(EVENT_ID, Set.of(200L))).thenReturn(List.of());

        assertThrows(NotFoundException.class, () -> requestService.changeRequestStatus(
                OWNER_ID, EVENT_ID, new EventRequestStatusUpdateRequest(List.of(200L), "CONFIRMED")));
    }

    @Test
    void notPendingRequestShouldCauseConflict() {
        mockEvent(0);
        ParticipationRequest confirmed = pending(100L);
        confirmed.setStatus(RequestStatus.CONFIRMED);
        when(requestRepository.findAllByEventIdAndIdIn(EVENT_ID, Set.of(100L))).thenReturn(List.of(confirmed));

        assertThrows(ConflictException.class, () -> requestService.changeRequestStatus(
                OWNER_ID, EVENT_ID, new EventRequestStatusUpdateRequest(List.of(100L), "REJECTED")));
    }

    @Test
    void confirmedCountsShouldBeLoadedInOneQuery() {
        when(requestRepository.countByEventIdsAndStatus(anyCollection(), eq(RequestStatus.CONFIRMED)))
                .thenReturn(List.of(count(1L, 3L), count(2L, 5L)));

        Map<Long, Long> counts = requestService.getConfirmedCounts(List.of(1L, 2L, 3L));

        assertEquals(Map.of(1L, 3L, 2L, 5L), counts);
    }

    private void mockEvent(int participantLimit) {
        when(externalChecks.requireOwnEvent(OWNER_ID, EVENT_ID)).thenReturn(
                new EventInternalDto(EVENT_ID, OWNER_ID, EventState.PUBLISHED, participantLimit, true));
    }

    private ParticipationRequest pending(long id) {
        return ParticipationRequest.builder()
                .id(id)
                .eventId(EVENT_ID)
                .requesterId(id + 1000)
                .created(LocalDateTime.now())
                .status(RequestStatus.PENDING)
                .build();
    }

    private EventRequestsCount count(long eventId, long confirmed) {
        return new EventRequestsCount() {
            @Override
            public Long getEventId() {
                return eventId;
            }

            @Override
            public Long getConfirmedRequests() {
                return confirmed;
            }
        };
    }
}
