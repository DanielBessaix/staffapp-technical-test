package com.staffapp.housekeeping.task;

import com.staffapp.housekeeping.tenant.CurrentEstablishment;
import com.staffapp.housekeeping.web.PageResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/tasks")
class TaskController {

    private final TaskService taskService;

    TaskController(TaskService taskService) {
        this.taskService = taskService;
    }

    @PostMapping
    ResponseEntity<TaskResponse> plan(@Valid @RequestBody PlanTaskRequest request) {
        var task = taskService.plan(CurrentEstablishment.getId(), request);
        return ResponseEntity.created(URI.create("/api/tasks/" + task.id())).body(task);
    }

    @GetMapping
    PageResponse<TaskResponse> list(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @RequestParam(required = false) TaskStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return taskService.list(CurrentEstablishment.getId(), date, status, page, size);
    }

    @GetMapping("/{id}")
    TaskResponse get(@PathVariable Long id) {
        return taskService.findById(CurrentEstablishment.getId(), id);
    }

    @PutMapping("/{id}/assignee")
    TaskResponse assign(@PathVariable Long id, @RequestBody AssignTaskRequest request) {
        return taskService.assign(CurrentEstablishment.getId(), id, request);
    }

    @PostMapping("/{id}/start")
    TaskResponse start(@PathVariable Long id, Authentication caller) {
        return taskService.start(CurrentEstablishment.getId(), id, caller);
    }

    @PostMapping("/{id}/complete")
    TaskResponse complete(@PathVariable Long id, Authentication caller) {
        return taskService.complete(CurrentEstablishment.getId(), id, caller);
    }
}
