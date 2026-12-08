package ru.practicum.ewm.request.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.ewm.api.dto.event.EventInternalDto;
import ru.practicum.ewm.api.exception.BadRequestException;
import ru.practicum.ewm.api.exception.ConflictException;
import ru.practicum.ewm.api.exception.NotFoundException;
import ru.practicum.ewm.request.dto.EventRequestStatusUpdateRequest;
import ru.practicum.ewm.request.dto.EventRequestStatusUpdateResult;
import ru.practicum.ewm.request.dto.ParticipationRequestDto;
import ru.practicum.ewm.request.mapper.RequestMapper;
import ru.practicum.ewm.request.model.ParticipationRequest;
import ru.practicum.ewm.request.model.RequestStatus;
import ru.practicum.ewm.request.repository.EventRequestsCount;
import ru.practicum.ewm.request.repository.ParticipationRequestRepository;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Заявки на участие в событиях текущего пользователя (сторона организатора)
 * и внутренний API для подсчёта подтверждённых заявок.
 */
@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class EventRequestService {

    private final ParticipationRequestRepository requestRepository;
    private final ExternalChecks externalChecks;

    public List<ParticipationRequestDto> getEventParticipants(Long userId, Long eventId) {
        log.info("Getting participants for event {} by user {}", eventId, userId);

        externalChecks.requireOwnEvent(userId, eventId);
        return RequestMapper.toDtoList(requestRepository.findAllByEventIdOrderByIdAsc(eventId));
    }

    @Transactional
    public EventRequestStatusUpdateResult changeRequestStatus(Long userId,
                                                              Long eventId,
                                                              EventRequestStatusUpdateRequest updateRequest) {
        log.info("Changing request status for event {} by user {}", eventId, userId);

        RequestStatus newStatus = parseTargetStatus(updateRequest.getStatus());
        EventInternalDto event = externalChecks.requireOwnEvent(userId, eventId);

        if (!Boolean.TRUE.equals(event.requestModeration())) {
            throw new BadRequestException("Request moderation is disabled for this event");
        }

        Set<Long> requestIds = new LinkedHashSet<>(updateRequest.getRequestIds());
        List<ParticipationRequest> requests = requestRepository.findAllByEventIdAndIdIn(eventId, requestIds);
        if (requests.size() != requestIds.size()) {
            // Часть заявок не существует или относится к другому событию
            throw new NotFoundException("Some requests were not found for event with id=" + eventId);
        }
        for (ParticipationRequest request : requests) {
            if (request.getStatus() != RequestStatus.PENDING) {
                throw new ConflictException("Request must have status PENDING");
            }
        }

        List<ParticipationRequest> confirmed = new ArrayList<>();
        List<ParticipationRequest> rejected = new ArrayList<>();

        if (newStatus == RequestStatus.REJECTED) {
            requests.forEach(request -> request.setStatus(RequestStatus.REJECTED));
            rejected.addAll(requests);
        } else {
            int limit = event.participantLimit();
            long confirmedCount = requestRepository.countByEventIdAndStatus(eventId, RequestStatus.CONFIRMED);
            if (limit != 0 && confirmedCount >= limit) {
                throw new ConflictException("The participant limit has been reached");
            }

            for (ParticipationRequest request : requests) {
                if (limit == 0 || confirmedCount < limit) {
                    request.setStatus(RequestStatus.CONFIRMED);
                    confirmed.add(request);
                    confirmedCount++;
                } else {
                    request.setStatus(RequestStatus.REJECTED);
                    rejected.add(request);
                }
            }

            if (limit != 0 && confirmedCount >= limit) {
                rejectRemainingPending(eventId, requestIds);
            }
        }

        requestRepository.saveAll(requests);
        return EventRequestStatusUpdateResult.builder()
                .confirmedRequests(RequestMapper.toDtoList(confirmed))
                .rejectedRequests(RequestMapper.toDtoList(rejected))
                .build();
    }

    /**
     * Число подтверждённых заявок по списку событий одним запросом к БД.
     */
    public Map<Long, Long> getConfirmedCounts(List<Long> eventIds) {
        if (eventIds == null || eventIds.isEmpty()) {
            return Map.of();
        }
        return requestRepository.countByEventIdsAndStatus(new LinkedHashSet<>(eventIds), RequestStatus.CONFIRMED)
                .stream()
                .collect(Collectors.toMap(EventRequestsCount::getEventId, EventRequestsCount::getConfirmedRequests));
    }

    /**
     * Есть ли у пользователя подтверждённая заявка на участие в событии.
     */
    public boolean hasConfirmedRequest(long userId, long eventId) {
        return requestRepository.existsByEventIdAndRequesterIdAndStatus(eventId, userId, RequestStatus.CONFIRMED);
    }

    /**
     * Лимит исчерпан: остальные ожидающие заявки события отклоняются.
     */
    private void rejectRemainingPending(Long eventId, Set<Long> processedIds) {
        List<ParticipationRequest> pending = requestRepository
                .findAllByEventIdAndStatus(eventId, RequestStatus.PENDING).stream()
                .filter(request -> !processedIds.contains(request.getId()))
                .toList();
        pending.forEach(request -> request.setStatus(RequestStatus.REJECTED));
        requestRepository.saveAll(pending);
        log.info("Participant limit of event {} reached, {} pending requests rejected", eventId, pending.size());
    }

    private RequestStatus parseTargetStatus(String status) {
        if ("CONFIRMED".equals(status)) {
            return RequestStatus.CONFIRMED;
        }
        if ("REJECTED".equals(status)) {
            return RequestStatus.REJECTED;
        }
        throw new BadRequestException("Unknown status: " + status);
    }
}
