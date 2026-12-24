package com.staffapp.housekeeping.task;

import com.staffapp.housekeeping.room.RoomRepository;
import com.staffapp.housekeeping.staff.Staff;
import com.staffapp.housekeeping.staff.StaffRepository;
import com.staffapp.housekeeping.web.InvalidFieldException;
import com.staffapp.housekeeping.web.PageResponse;
import com.staffapp.housekeeping.web.ResourceNotFoundException;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TaskService {

    private static final int MAX_PAGE_SIZE = 100;

    private static final Sort LIST_ORDER = Sort.by(
            Sort.Order.desc("scheduledOn"), Sort.Order.asc("room.number"), Sort.Order.asc("id"));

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
        var task = Task.plan(room, request.date(), assignee, request.comment(), now());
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
     * Starts a task of an establishment. Only a manager or the task's assignee may start it.
     */
    @Transactional
    public TaskResponse start(Long establishmentId, Long taskId, Authentication caller) {
        var task = findTaskByCallerAndEstablishment(caller, taskId, establishmentId);
        task.start(LocalDate.now(clock), now());
        return TaskResponse.from(task);
    }

    /**
     * Completes a task of an establishment. Only a manager or the task's assignee may complete it.
     */
    @Transactional
    public TaskResponse complete(Long establishmentId, Long taskId, Authentication caller) {
        var task = findTaskByCallerAndEstablishment(caller, taskId, establishmentId);
        task.complete(now());
        return TaskResponse.from(task);
    }

    /**
     * Returns a task of an establishment.
     */
    @Transactional(readOnly = true)
    public TaskResponse findById(Long establishmentId, Long taskId) {
        return TaskResponse.from(findTask(taskId, establishmentId));
    }

    /**
     * Lists the tasks of an establishment, optionally of one day and/or one status, most recent day first, then by
     * room number.
     */
    @Transactional(readOnly = true)
    public PageResponse<TaskResponse> list(Long establishmentId, LocalDate date, TaskStatus status, int page,
            int size) {
        if (page < 0) {
            throw new InvalidFieldException("page", "must be 0 or more");
        }
        if (size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidFieldException("size", "must be between 1 and " + MAX_PAGE_SIZE);
        }
        var pageRequest = PageRequest.of(page, size, LIST_ORDER);
        return PageResponse.from(taskRepository.search(establishmentId, date, status, pageRequest)
                .map(TaskResponse::from));
    }

    /**
     * Finds the task first, so another establishment's task answers 404 before any role check.
     */
    private Task findTaskByCallerAndEstablishment(Authentication caller, Long taskId, Long establishmentId) {
        var task = findTask(taskId, establishmentId);
        if (!isManager(caller) && !isAssignee(caller, task)) {
            throw new AccessDeniedException("Only the assignee or a manager can change this task");
        }
        return task;
    }

    private static boolean isManager(Authentication caller) {
        return caller.getAuthorities().stream()
                .anyMatch(authority -> "ROLE_MANAGER".equals(authority.getAuthority()));
    }

    private static boolean isAssignee(Authentication caller, Task task) {
        return task.getAssignee() != null && task.getAssignee().getUsername().equals(caller.getName());
    }

    // Truncated to the database precision, so the response matches what a later read returns
    private Instant now() {
        return clock.instant().truncatedTo(ChronoUnit.MICROS);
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
