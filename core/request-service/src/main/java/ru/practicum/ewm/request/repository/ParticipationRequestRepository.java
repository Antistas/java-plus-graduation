package ru.practicum.ewm.request.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.practicum.ewm.request.model.ParticipationRequest;
import ru.practicum.ewm.request.model.RequestStatus;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ParticipationRequestRepository extends JpaRepository<ParticipationRequest, Long> {

    List<ParticipationRequest> findAllByRequesterIdOrderByIdAsc(Long userId);

    List<ParticipationRequest> findAllByEventIdOrderByIdAsc(Long eventId);

    List<ParticipationRequest> findAllByEventIdAndIdIn(Long eventId, Collection<Long> ids);

    List<ParticipationRequest> findAllByEventIdAndStatus(Long eventId, RequestStatus status);

    Optional<ParticipationRequest> findByIdAndRequesterId(Long requestId, Long userId);

    boolean existsByEventIdAndRequesterId(Long eventId, Long userId);

    boolean existsByEventIdAndRequesterIdAndStatus(Long eventId, Long userId, RequestStatus status);

    long countByEventIdAndStatus(Long eventId, RequestStatus status);

    @Query("""
            SELECT r.eventId AS eventId,
                   COUNT(r.id) AS confirmedRequests
            FROM ParticipationRequest r
            WHERE r.eventId IN :eventIds
              AND r.status = :status
            GROUP BY r.eventId
            """)
    List<EventRequestsCount> countByEventIdsAndStatus(
            @Param("eventIds") Collection<Long> eventIds,
            @Param("status") RequestStatus status
    );
}
