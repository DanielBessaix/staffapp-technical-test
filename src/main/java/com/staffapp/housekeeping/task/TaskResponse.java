package com.staffapp.housekeeping.task;

import java.time.Instant;
import java.time.LocalDate;

public record TaskResponse(
        Long id,
        Long roomId,
        String roomNumber,
        LocalDate date,
        TaskStatus status,
        Long assigneeId,
        String assigneeFirstName,
        String comment,
        Instant createdAt,
        Instant startedAt,
        Instant doneAt) {

    static TaskResponse from(Task task) {
        var assignee = task.getAssignee();
        return new TaskResponse(
                task.getId(),
                task.getRoom().getId(),
                task.getRoom().getNumber(),
                task.getScheduledOn(),
                task.getStatus(),
                assignee == null ? null : assignee.getId(),
                assignee == null ? null : assignee.getFirstName(),
                task.getComment(),
                task.getCreatedAt(),
                task.getStartedAt(),
                task.getDoneAt());
    }
}
