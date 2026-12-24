package com.staffapp.housekeeping.task;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

interface TaskRepository extends JpaRepository<Task, Long> {

    Optional<Task> findByIdAndEstablishmentId(Long id, Long establishmentId);
}
