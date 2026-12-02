package ru.practicum.ewm.event.repository;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.practicum.ewm.api.dto.event.EventState;
import ru.practicum.ewm.event.model.Event;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface EventRepository extends JpaRepository<Event, Long>, JpaSpecificationExecutor<Event> {

    List<Event> findAllByInitiatorId(Long userId, Pageable pageable);

    Optional<Event> findByIdAndInitiatorId(Long eventId, Long userId);

    Optional<Event> findByIdAndState(Long id, EventState state);

    boolean existsByCategoryId(Long categoryId);

    /**
     * Публичный поиск. Фильтр onlyAvailable требует числа подтверждённых заявок
     * из request-service, поэтому применяется в сервисе, а не в запросе.
     */
    @Query("""
            SELECT e
            FROM Event e
            JOIN FETCH e.category
            WHERE e.state = :state
              AND (
                  :textEmpty = TRUE
                  OR LOWER(e.annotation) LIKE CONCAT('%', :text, '%')
                  OR LOWER(e.description) LIKE CONCAT('%', :text, '%')
              )
              AND (
                  :categoriesEmpty = TRUE
                  OR e.category.id IN :categories
              )
              AND (:paidEmpty = TRUE OR e.paid = :paid)
              AND e.eventDate >= :start
              AND e.eventDate <= :end
            ORDER BY e.eventDate ASC, e.id ASC
            """)
    List<Event> findPublicEvents(
            @Param("state") EventState state,
            @Param("text") String text,
            @Param("textEmpty") boolean textEmpty,
            @Param("categories") List<Long> categories,
            @Param("categoriesEmpty") boolean categoriesEmpty,
            @Param("paid") boolean paid,
            @Param("paidEmpty") boolean paidEmpty,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            Pageable pageable
    );
}
