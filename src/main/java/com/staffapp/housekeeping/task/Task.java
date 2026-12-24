package com.staffapp.housekeeping.task;

import com.staffapp.housekeeping.establishment.Establishment;
import com.staffapp.housekeeping.room.Room;
import com.staffapp.housekeeping.staff.Staff;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.time.LocalDate;

/**
 * The cleaning of a room planned for a day. A room has at most one open ({@code TODO} or {@code IN_PROGRESS}) task
 * per day, enforced by the {@code uk_tasks_open_room_day} index.
 */
@Entity
@Table(name = "tasks")
public class Task {

    /** Name of the partial unique index allowing one open task per room and day. */
    public static final String OPEN_TASK_PER_ROOM_AND_DAY = "uk_tasks_open_room_day";

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Establishment establishment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Room room;

    @ManyToOne(fetch = FetchType.LAZY)
    private Staff assignee;

    private LocalDate scheduledOn;

    @Enumerated(EnumType.STRING)
    private TaskStatus status;

    private String comment;

    private Instant createdAt;

    private Instant startedAt;

    private Instant doneAt;

    @Version
    private Long version;

    protected Task() {
    }

    /**
     * Plans a {@code TODO} task in the room's establishment. The caller checks that the assignee, if any, belongs to
     * the same establishment.
     */
    static Task plan(Room room, LocalDate scheduledOn, Staff assignee, String comment, Instant now) {
        var task = new Task();
        task.establishment = room.getEstablishment();
        task.room = room;
        task.assignee = assignee;
        task.scheduledOn = scheduledOn;
        task.status = TaskStatus.TODO;
        task.comment = comment;
        task.createdAt = now;
        return task;
    }

    /**
     * Sets, replaces or removes ({@code null}) the assignee. Only a task still to do can change hands.
     */
    void assignTo(Staff newAssignee) {
        if (status != TaskStatus.TODO) {
            throw new InvalidTaskStateException("Only a TODO task can be assigned, this one is " + status);
        }
        assignee = newAssignee;
    }

    /**
     * Moves a {@code TODO} task to {@code IN_PROGRESS}, not before its planned day.
     */
    void start(LocalDate today, Instant now) {
        if (status != TaskStatus.TODO) {
            throw new InvalidTaskStateException("Only a TODO task can be started, this one is " + status);
        }
        if (scheduledOn.isAfter(today)) {
            throw new InvalidTaskStateException("The task is planned for " + scheduledOn + ", it cannot start yet");
        }
        status = TaskStatus.IN_PROGRESS;
        startedAt = now;
    }

    /**
     * Moves an {@code IN_PROGRESS} task to {@code DONE}. The done time never precedes the start time, even if the
     * clock stepped back.
     */
    void complete(Instant now) {
        if (status != TaskStatus.IN_PROGRESS) {
            throw new InvalidTaskStateException("Only an IN_PROGRESS task can be completed, this one is " + status);
        }
        status = TaskStatus.DONE;
        doneAt = now.isBefore(startedAt) ? startedAt : now;
    }

    public Long getId() {
        return id;
    }

    public Establishment getEstablishment() {
        return establishment;
    }

    public Room getRoom() {
        return room;
    }

    public Staff getAssignee() {
        return assignee;
    }

    public LocalDate getScheduledOn() {
        return scheduledOn;
    }

    public TaskStatus getStatus() {
        return status;
    }

    public String getComment() {
        return comment;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getStartedAt() {
        return startedAt;
    }

    public Instant getDoneAt() {
        return doneAt;
    }
}
