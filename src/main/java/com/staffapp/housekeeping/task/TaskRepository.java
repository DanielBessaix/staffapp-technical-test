package com.staffapp.housekeeping.task;

import java.time.LocalDate;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface TaskRepository extends JpaRepository<Task, Long> {

    Optional<Task> findByIdAndEstablishmentId(Long id, Long establishmentId);

    /**
     * Tasks of an establishment, optionally of one day and/or one status ({@code null} means no filter). Room and
     * assignee are fetched in the same query. The date is cast because the driver sends it untyped and PostgreSQL
     * cannot otherwise type {@code ? IS NULL}.
     */
    @Query(value = """
            SELECT t FROM Task t
            JOIN FETCH t.room
            LEFT JOIN FETCH t.assignee
            WHERE t.establishment.id = :establishmentId
              AND (CAST(:date AS LocalDate) IS NULL OR t.scheduledOn = :date)
              AND (:status IS NULL OR t.status = :status)""",
            countQuery = """
            SELECT count(t) FROM Task t
            WHERE t.establishment.id = :establishmentId
              AND (CAST(:date AS LocalDate) IS NULL OR t.scheduledOn = :date)
              AND (:status IS NULL OR t.status = :status)""")
    Page<Task> search(@Param("establishmentId") Long establishmentId, @Param("date") LocalDate date,
            @Param("status") TaskStatus status, Pageable pageable);
}
