package com.staffapp.housekeeping.task;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

public record PlanTaskRequest(
        @NotNull Long roomId,
        @NotNull LocalDate date,
        Long assigneeId,
        @Size(max = 500) String comment) {
}
