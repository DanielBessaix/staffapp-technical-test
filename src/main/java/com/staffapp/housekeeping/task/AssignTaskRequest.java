package com.staffapp.housekeeping.task;

/**
 * The employee to assign, or {@code null} to unassign the task.
 */
public record AssignTaskRequest(Long assigneeId) {
}
