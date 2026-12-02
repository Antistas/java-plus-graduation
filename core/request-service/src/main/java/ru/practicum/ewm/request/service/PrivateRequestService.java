package ru.practicum.ewm.request.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.practicum.ewm.api.dto.event.EventInternalDto;
import ru.practicum.ewm.api.dto.event.EventState;
import ru.practicum.ewm.api.exception.BadRequestException;
import ru.practicum.ewm.api.exception.ConflictException;
import ru.practicum.ewm.api.exception.NotFoundException;
import ru.practicum.ewm.request.dto.ParticipationRequestDto;
import ru.practicum.ewm.request.mapper.RequestMapper;
import ru.practicum.ewm.request.model.ParticipationRequest;
import ru.practicum.ewm.request.model.RequestStatus;
import ru.practicum.ewm.request.repository.ParticipationRequestRepository;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Заявки текущего пользователя на участие в чужих событиях.
 */
@Service
@Slf4j
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class PrivateRequestService {

    private final ParticipationRequestRepository requestRepository;
    private final ExternalChecks externalChecks;

    public List<ParticipationRequestDto> getUserRequests(Long userId) {
        log.info("Getting requests for user with id: {}", userId);

        externalChecks.checkUserIfAvailable(userId);
        return RequestMapper.toDtoList(requestRepository.findAllByRequesterIdOrderByIdAsc(userId));
    }

    @Transactional
    public ParticipationRequestDto addParticipationRequest(Long userId, Long eventId) {
        log.info("Adding participation request: userId={}, eventId={}", userId, eventId);

        externalChecks.requireUser(userId);
        EventInternalDto event = externalChecks.requireEvent(eventId);

        if (event.initiatorId().equals(userId)) {
            throw new ConflictException("Event initiator cannot participate in own event");
        }
        if (event.state() != EventState.PUBLISHED) {
            throw new ConflictException("Cannot participate in unpublished event");
        }
        if (requestRepository.existsByEventIdAndRequesterId(eventId, userId)) {
            throw new ConflictException("Duplicate request already exists");
        }

        int limit = event.participantLimit();
        long confirmedCount = requestRepository.countByEventIdAndStatus(eventId, RequestStatus.CONFIRMED);
        if (limit != 0 && confirmedCount >= limit) {
            throw new ConflictException("Participant limit has been reached");
        }

        boolean autoConfirm = !Boolean.TRUE.equals(event.requestModeration()) || limit == 0;
        ParticipationRequest request = ParticipationRequest.builder()
                .eventId(eventId)
                .requesterId(userId)
                .created(LocalDateTime.now())
                .status(autoConfirm ? RequestStatus.CONFIRMED : RequestStatus.PENDING)
                .build();

        ParticipationRequest saved = requestRepository.save(request);
        log.info("Participation request created with id: {}", saved.getId());
        return RequestMapper.toParticipationRequestDto(saved);
    }

    @Transactional
    public ParticipationRequestDto cancelRequest(Long userId, Long requestId) {
        log.info("Canceling request: userId={}, requestId={}", userId, requestId);

        externalChecks.checkUserIfAvailable(userId);

        ParticipationRequest request = requestRepository.findByIdAndRequesterId(requestId, userId)
                .orElseThrow(() -> new NotFoundException("Request with id=" + requestId + " was not found"));

        if (request.getStatus() == RequestStatus.REJECTED || request.getStatus() == RequestStatus.CANCELED) {
            throw new BadRequestException("Request cannot be canceled because it is already " + request.getStatus());
        }

        request.setStatus(RequestStatus.CANCELED);
        ParticipationRequest canceled = requestRepository.save(request);
        log.info("Request {} canceled", requestId);
        return RequestMapper.toParticipationRequestDto(canceled);
    }
}
