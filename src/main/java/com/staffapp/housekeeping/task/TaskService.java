package com.staffapp.housekeeping.task;

import com.staffapp.housekeeping.room.RoomRepository;
import com.staffapp.housekeeping.staff.Staff;
import com.staffapp.housekeeping.staff.StaffRepository;
import com.staffapp.housekeeping.web.InvalidFieldException;
import com.staffapp.housekeeping.web.ResourceNotFoundException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TaskService {

    private final TaskRepository taskRepository;
    private final RoomRepository roomRepository;
    private final StaffRepository staffRepository;
    private final Clock clock;

    TaskService(TaskRepository taskRepository, RoomRepository roomRepository,
            StaffRepository staffRepository, Clock clock) {
        this.taskRepository = taskRepository;
        this.roomRepository = roomRepository;
        this.staffRepository = staffRepository;
        this.clock = clock;
    }

    /**
     * Plans a task in an establishment. The room and the assignee must belong to it, and the room must not
     * already have an open task that day (enforced by the database, answers 409).
     */
    @PreAuthorize("hasRole('MANAGER')")
    @Transactional
    public TaskResponse plan(Long establishmentId, PlanTaskRequest request) {
        if (request.date().isBefore(LocalDate.now(clock))) {
            throw new InvalidFieldException("date", "must be today or later");
        }
        var room = roomRepository.findByIdAndEstablishmentId(request.roomId(), establishmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Room not found: " + request.roomId()));
        var assignee = request.assigneeId() == null ? null : findStaff(request.assigneeId(), establishmentId);
        // Truncated to the database precision, so the response matches what a later read returns
        var now = clock.instant().truncatedTo(ChronoUnit.MICROS);
        var task = Task.plan(room, request.date(), assignee, request.comment(), now);
        return TaskResponse.from(taskRepository.saveAndFlush(task));
    }

    /**
     * Sets, replaces or removes the assignee of a {@code TODO} task of an establishment.
     */
    @PreAuthorize("hasRole('MANAGER')")
    @Transactional
    public TaskResponse assign(Long establishmentId, Long taskId, AssignTaskRequest request) {
        var task = findTask(taskId, establishmentId);
        var assignee = request.assigneeId() == null ? null : findStaff(request.assigneeId(), establishmentId);
        task.assignTo(assignee);
        return TaskResponse.from(task);
    }

    /**
     * Returns a task of an establishment.
     */
    @Transactional(readOnly = true)
    public TaskResponse findById(Long establishmentId, Long taskId) {
        return TaskResponse.from(findTask(taskId, establishmentId));
    }

    private Task findTask(Long id, Long establishmentId) {
        return taskRepository.findByIdAndEstablishmentId(id, establishmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Task not found: " + id));
    }

    private Staff findStaff(Long id, Long establishmentId) {
        return staffRepository.findByIdAndEstablishmentId(id, establishmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Staff not found: " + id));
    }
}
