package com.staffapp.housekeeping.task;

import static org.assertj.core.api.Assertions.assertThat;

import com.staffapp.housekeeping.DemoData;
import com.staffapp.housekeeping.TestJwtFactory;
import com.staffapp.housekeeping.TestcontainersConfiguration;
import com.staffapp.housekeeping.tenant.TenantFilter;
import java.time.Clock;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.assertj.core.api.InstanceOfAssertFactories;
import org.assertj.core.api.ListAssert;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.test.web.servlet.assertj.MvcTestResult;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class TaskControllerTest {

    private static final long ALICE = 1L;
    private static final long BOB = 2L;
    private static final long MARC = 3L;
    private static final long CLAIRE = 4L;
    private static final long ROOM_B01 = 11L;
    private static final long ROOM_B02 = 12L;

    @Autowired
    private MockMvcTester mvc;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private Clock clock;

    private LocalDate today;

    @BeforeEach
    void setUp() {
        jdbcTemplate.update("DELETE FROM tasks");
        today = LocalDate.now(clock);
    }

    @Test
    @DisplayName("A manager plans an unassigned task with a comment")
    void managerPlansAnUnassignedTask() {
        var result = plan("marc", DemoData.ESTABLISHMENT_A, """
                { "roomId": 1, "date": "%s", "comment": "check the terrace" }""".formatted(today));

        assertThat(result).hasStatus(HttpStatus.CREATED)
                .bodyJson().isLenientlyEqualTo("""
                        { "roomId": 1, "roomNumber": "A01", "date": "%s", "status": "TODO", "assigneeId": null,
                          "comment": "check the terrace", "startedAt": null, "doneAt": null }""".formatted(today))
                .hasPath("$.createdAt");
        assertThat(result.getResponse().getHeader(HttpHeaders.LOCATION)).matches("/api/tasks/\\d+");
    }

    @Test
    @DisplayName("A manager plans a task and assigns it right away")
    void managerPlansAndAssignsATask() {
        var result = plan("marc", DemoData.ESTABLISHMENT_A, """
                { "roomId": 2, "date": "%s", "assigneeId": %d }""".formatted(today.plusDays(1), ALICE));

        assertThat(result).hasStatus(HttpStatus.CREATED)
                .bodyJson().isLenientlyEqualTo("""
                        { "status": "TODO", "assigneeId": %d, "assigneeFirstName": "Alice" }""".formatted(ALICE));
    }

    @Test
    @DisplayName("A manager can assign a task to himself")
    void managerAssignsATaskToHimself() {
        var result = plan("marc", DemoData.ESTABLISHMENT_A, """
                { "roomId": 3, "date": "%s", "assigneeId": %d }""".formatted(today, MARC));

        assertThat(result).hasStatus(HttpStatus.CREATED)
                .bodyJson().isLenientlyEqualTo("""
                        { "assigneeId": %d }""".formatted(MARC));
    }

    @Test
    @DisplayName("A staff member cannot plan a task")
    void staffCannotPlanATask() {
        var result = plan("alice", DemoData.ESTABLISHMENT_A, """
                { "roomId": 1, "date": "%s" }""".formatted(today));

        assertThat(result).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(taskCount()).isZero();
    }

    @Test
    @DisplayName("Rejects a task without a date")
    void rejectsATaskWithoutADate() {
        assertRejected(plan("marc", DemoData.ESTABLISHMENT_A, """
                { "roomId": 1 }"""), "date");
    }

    @Test
    @DisplayName("Rejects a task without a room")
    void rejectsATaskWithoutARoom() {
        assertRejected(plan("marc", DemoData.ESTABLISHMENT_A, """
                { "date": "%s" }""".formatted(today)), "roomId");
    }

    @Test
    @DisplayName("Rejects a malformed date")
    void rejectsAMalformedDate() {
        assertRejected(plan("marc", DemoData.ESTABLISHMENT_A, """
                { "roomId": 1, "date": "2026-13-45" }"""), "date");
    }

    @Test
    @DisplayName("Rejects a date in the past")
    void rejectsADateInThePast() {
        assertRejected(plan("marc", DemoData.ESTABLISHMENT_A, """
                { "roomId": 1, "date": "%s" }""".formatted(today.minusDays(1))), "date");

        assertThat(taskCount()).isZero();
    }

    @Test
    @DisplayName("Rejects a comment over 500 characters")
    void rejectsACommentOver500Characters() {
        assertRejected(plan("marc", DemoData.ESTABLISHMENT_A, """
                { "roomId": 1, "date": "%s", "comment": "%s" }""".formatted(today, "x".repeat(501))), "comment");
    }

    @Test
    @DisplayName("A room of another establishment is not found")
    void roomOfAnotherEstablishmentIsNotFound() {
        var result = plan("marc", DemoData.ESTABLISHMENT_A, """
                { "roomId": %d, "date": "%s" }""".formatted(ROOM_B01, today));

        assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(taskCount()).isZero();
    }

    @Test
    @DisplayName("An unknown room is not found")
    void unknownRoomIsNotFound() {
        var result = plan("marc", DemoData.ESTABLISHMENT_A, """
                { "roomId": 999999, "date": "%s" }""".formatted(today));

        assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("An assignee of another establishment is not found")
    void assigneeOfAnotherEstablishmentIsNotFound() {
        var result = plan("marc", DemoData.ESTABLISHMENT_A, """
                { "roomId": 1, "date": "%s", "assigneeId": %d }""".formatted(today, CLAIRE));

        assertThat(result).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(taskCount()).isZero();
    }

    @Test
    @DisplayName("Rejects a second open task on the same room and day")
    void rejectsADuplicateOpenTask() {
        var body = """
                { "roomId": 4, "date": "%s" }""".formatted(today);
        assertThat(plan("marc", DemoData.ESTABLISHMENT_A, body)).hasStatus(HttpStatus.CREATED);

        assertThat(plan("marc", DemoData.ESTABLISHMENT_A, body)).hasStatus(HttpStatus.CONFLICT)
                .bodyJson().hasPath("$.detail");
        assertThat(taskCount()).isOne();
    }

    @Test
    @DisplayName("Plans the same room on another day")
    void plansTheSameRoomOnAnotherDay() {
        assertThat(plan("marc", DemoData.ESTABLISHMENT_A, """
                { "roomId": 4, "date": "%s" }""".formatted(today))).hasStatus(HttpStatus.CREATED);

        assertThat(plan("marc", DemoData.ESTABLISHMENT_A, """
                { "roomId": 4, "date": "%s" }""".formatted(today.plusDays(1)))).hasStatus(HttpStatus.CREATED);
    }

    @Test
    @DisplayName("Plans a room again on a day its previous task is done")
    void plansARoomAlongsideADoneTask() {
        insertTask(DemoData.ESTABLISHMENT_A, 4L, null, today, "DONE");

        assertThat(plan("marc", DemoData.ESTABLISHMENT_A, """
                { "roomId": 4, "date": "%s" }""".formatted(today))).hasStatus(HttpStatus.CREATED);
    }

    @Test
    @DisplayName("A manager assigns an unassigned task")
    void managerAssignsAnUnassignedTask() {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, null, today, "TODO");

        assertThat(assign("marc", DemoData.ESTABLISHMENT_A, taskId, BOB)).hasStatusOk()
                .bodyJson().isLenientlyEqualTo("""
                        { "id": %d, "assigneeId": %d, "assigneeFirstName": "Bob" }""".formatted(taskId, BOB));
        assertThat(assigneeOf(taskId)).isEqualTo(BOB);
    }

    @Test
    @DisplayName("A manager reassigns a task to another employee")
    void managerReassignsATask() {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, BOB, today, "TODO");

        assertThat(assign("marc", DemoData.ESTABLISHMENT_A, taskId, ALICE)).hasStatusOk()
                .bodyJson().isLenientlyEqualTo("""
                        { "assigneeId": %d }""".formatted(ALICE));
        assertThat(assigneeOf(taskId)).isEqualTo(ALICE);
    }

    @Test
    @DisplayName("A manager unassigns a task")
    void managerUnassignsATask() {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, BOB, today, "TODO");

        assertThat(assign("marc", DemoData.ESTABLISHMENT_A, taskId, null)).hasStatusOk()
                .bodyJson().isLenientlyEqualTo("""
                        { "assigneeId": null }""");
        assertThat(assigneeOf(taskId)).isNull();
    }

    @Test
    @DisplayName("A staff member cannot change the assignee")
    void staffCannotAssignATask() {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, BOB, today, "TODO");

        assertThat(assign("alice", DemoData.ESTABLISHMENT_A, taskId, ALICE)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(assigneeOf(taskId)).isEqualTo(BOB);
    }

    @Test
    @DisplayName("A task of another establishment cannot be assigned")
    void taskOfAnotherEstablishmentCannotBeAssigned() {
        var taskId = insertTask(DemoData.ESTABLISHMENT_B, ROOM_B01, CLAIRE, today, "TODO");

        assertThat(assign("marc", DemoData.ESTABLISHMENT_A, taskId, BOB)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(assigneeOf(taskId)).isEqualTo(CLAIRE);
    }

    @Test
    @DisplayName("An assignee of another establishment is not found when assigning")
    void assigneeOfAnotherEstablishmentCannotBeAssigned() {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, BOB, today, "TODO");

        assertThat(assign("marc", DemoData.ESTABLISHMENT_A, taskId, CLAIRE)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(assigneeOf(taskId)).isEqualTo(BOB);
    }

    @Test
    @DisplayName("A task in progress cannot be reassigned")
    void taskInProgressCannotBeReassigned() {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, BOB, today, "IN_PROGRESS");

        assertThat(assign("marc", DemoData.ESTABLISHMENT_A, taskId, ALICE)).hasStatus(HttpStatus.CONFLICT)
                .bodyJson().hasPath("$.detail");
        assertThat(assigneeOf(taskId)).isEqualTo(BOB);
    }

    @Test
    @DisplayName("A staff member reads a task of their establishment")
    void staffReadsATaskOfTheirEstablishment() {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, BOB, today, "TODO");

        assertThat(get("alice", DemoData.ESTABLISHMENT_A, taskId)).hasStatusOk()
                .bodyJson().isLenientlyEqualTo("""
                        { "id": %d, "roomId": 5, "roomNumber": "A05", "date": "%s", "status": "TODO",
                          "assigneeId": %d, "assigneeFirstName": "Bob" }""".formatted(taskId, today, BOB))
                .hasPath("$.createdAt");
    }

    @Test
    @DisplayName("A task of another establishment is hidden")
    void taskOfAnotherEstablishmentIsHidden() {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, BOB, today, "TODO");

        assertThat(get("claire", DemoData.ESTABLISHMENT_B, taskId)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("A staff member lists the tasks of their establishment only")
    void staffListsTheTasksOfTheirEstablishment() {
        var todo = insertTask(DemoData.ESTABLISHMENT_A, 5L, BOB, today, "TODO");
        var doneYesterday = insertTask(DemoData.ESTABLISHMENT_A, 6L, null, today.minusDays(1), "DONE");
        insertTask(DemoData.ESTABLISHMENT_B, ROOM_B01, CLAIRE, today, "TODO");

        var result = list("alice", DemoData.ESTABLISHMENT_A, "");

        assertTaskIds(result).containsExactlyInAnyOrder(todo, doneYesterday);
        assertThat(result).bodyJson().isLenientlyEqualTo("""
                { "totalElements": 2,
                  "content": [ { "id": %d, "roomId": 5, "roomNumber": "A05", "date": "%s", "status": "TODO",
                                 "assigneeId": %d, "assigneeFirstName": "Bob" },
                               { "id": %d } ] }""".formatted(todo, today, BOB, doneYesterday))
                .hasPath("$.content[0].createdAt");
    }

    @Test
    @DisplayName("A manager lists the tasks of their establishment only")
    void managerListsTheTasksOfTheirEstablishment() {
        var todo = insertTask(DemoData.ESTABLISHMENT_A, 5L, BOB, today, "TODO");
        insertTask(DemoData.ESTABLISHMENT_B, ROOM_B01, CLAIRE, today, "TODO");

        assertTaskIds(list("marc", DemoData.ESTABLISHMENT_A, "")).containsExactly(todo);
    }

    @Test
    @DisplayName("Tasks of another establishment are never listed, with or without filters")
    void tasksOfAnotherEstablishmentAreNeverListed() {
        insertTask(DemoData.ESTABLISHMENT_A, 5L, BOB, today, "IN_PROGRESS");
        var otherInProgress = insertTask(DemoData.ESTABLISHMENT_B, ROOM_B01, CLAIRE, today, "IN_PROGRESS");
        var otherTodo = insertTask(DemoData.ESTABLISHMENT_B, ROOM_B02, null, today, "TODO");

        for (var query : new String[] {"", "?date=" + today, "?status=IN_PROGRESS", "?status=TODO"}) {
            assertTaskIds(list("alice", DemoData.ESTABLISHMENT_A, query))
                    .as("tasks listed for '%s'", query)
                    .doesNotContain(otherInProgress, otherTodo);
        }
    }

    @Test
    @DisplayName("Listing with the header of another establishment is forbidden")
    void listingWithTheHeaderOfAnotherEstablishmentIsForbidden() {
        insertTask(DemoData.ESTABLISHMENT_B, ROOM_B01, CLAIRE, today, "TODO");

        assertThat(list("alice", DemoData.ESTABLISHMENT_B, "")).hasStatus(HttpStatus.FORBIDDEN);
    }

    @Test
    @DisplayName("Listing the tasks requires authentication")
    void listingRequiresAuthentication() {
        var result = mvc.get().uri("/api/tasks")
                .header(TenantFilter.ESTABLISHMENT_HEADER, DemoData.ESTABLISHMENT_A)
                .exchange();

        assertThat(result).hasStatus(HttpStatus.UNAUTHORIZED);
    }

    @Test
    @DisplayName("The date filter keeps the tasks of that day only")
    void dateFilterKeepsTheTasksOfThatDay() {
        var todayTask = insertTask(DemoData.ESTABLISHMENT_A, 1L, null, today, "TODO");
        var todayDone = insertTask(DemoData.ESTABLISHMENT_A, 2L, null, today, "DONE");
        insertTask(DemoData.ESTABLISHMENT_A, 1L, null, today.plusDays(1), "TODO");
        insertTask(DemoData.ESTABLISHMENT_A, 1L, null, today.minusDays(1), "DONE");

        assertTaskIds(list("alice", DemoData.ESTABLISHMENT_A, "?date=" + today))
                .containsExactlyInAnyOrder(todayTask, todayDone);
    }

    @Test
    @DisplayName("The status filter keeps the tasks with that status, whatever their day")
    void statusFilterKeepsTheTasksWithThatStatusAcrossDays() {
        var yesterdayInProgress = insertTask(DemoData.ESTABLISHMENT_A, 1L, BOB, today.minusDays(1), "IN_PROGRESS");
        var todayInProgress = insertTask(DemoData.ESTABLISHMENT_A, 2L, ALICE, today, "IN_PROGRESS");
        insertTask(DemoData.ESTABLISHMENT_A, 3L, null, today, "TODO");
        insertTask(DemoData.ESTABLISHMENT_A, 4L, null, today, "DONE");

        assertTaskIds(list("alice", DemoData.ESTABLISHMENT_A, "?status=IN_PROGRESS"))
                .containsExactlyInAnyOrder(yesterdayInProgress, todayInProgress);
    }

    @Test
    @DisplayName("The date and status filters combine")
    void dateAndStatusFiltersCombine() {
        var todayTodo = insertTask(DemoData.ESTABLISHMENT_A, 1L, null, today, "TODO");
        insertTask(DemoData.ESTABLISHMENT_A, 2L, null, today, "DONE");
        insertTask(DemoData.ESTABLISHMENT_A, 1L, null, today.plusDays(1), "TODO");

        assertTaskIds(list("alice", DemoData.ESTABLISHMENT_A, "?date=" + today + "&status=TODO"))
                .containsExactly(todayTodo);
    }

    @Test
    @DisplayName("Without filter, every task of the establishment is listed, whatever its day or status")
    void withoutFilterEveryTaskIsListed() {
        var yesterdayDone = insertTask(DemoData.ESTABLISHMENT_A, 1L, null, today.minusDays(1), "DONE");
        var todayInProgress = insertTask(DemoData.ESTABLISHMENT_A, 2L, null, today, "IN_PROGRESS");
        var tomorrowTodo = insertTask(DemoData.ESTABLISHMENT_A, 3L, null, today.plusDays(1), "TODO");

        assertTaskIds(list("alice", DemoData.ESTABLISHMENT_A, ""))
                .containsExactlyInAnyOrder(yesterdayDone, todayInProgress, tomorrowTodo);
    }

    @Test
    @DisplayName("Tasks are listed most recent day first, then by room number")
    void tasksAreSortedByDayThenRoomNumber() {
        var room2Today = insertTask(DemoData.ESTABLISHMENT_A, 2L, null, today, "TODO");
        var room1Today = insertTask(DemoData.ESTABLISHMENT_A, 1L, null, today, "TODO");
        var room1Tomorrow = insertTask(DemoData.ESTABLISHMENT_A, 1L, null, today.plusDays(1), "TODO");

        assertTaskIds(list("alice", DemoData.ESTABLISHMENT_A, ""))
                .containsExactly(room1Tomorrow, room1Today, room2Today);
    }

    @Test
    @DisplayName("The second page holds the tasks after the first one, with the totals")
    void secondPageHoldsTheRemainingTasks() {
        insertTask(DemoData.ESTABLISHMENT_A, 1L, null, today, "TODO");
        insertTask(DemoData.ESTABLISHMENT_A, 2L, null, today, "TODO");
        var third = insertTask(DemoData.ESTABLISHMENT_A, 3L, null, today, "TODO");

        var result = list("alice", DemoData.ESTABLISHMENT_A, "?page=1&size=2");

        assertTaskIds(result).containsExactly(third);
        assertThat(result).bodyJson().isLenientlyEqualTo("""
                { "page": 1, "size": 2, "totalElements": 3, "totalPages": 2 }""");
    }

    @Test
    @DisplayName("Without page and size, the first page of 50 tasks is returned")
    void defaultPageIsTheFirstOf50() {
        assertThat(list("alice", DemoData.ESTABLISHMENT_A, "")).hasStatusOk()
                .bodyJson().isLenientlyEqualTo("""
                        { "page": 0, "size": 50 }""");
    }

    @ParameterizedTest(name = "Rejects {0}")
    @CsvSource({
            "status=CLEAN, status",
            "date=24-12-2026, date",
            "page=-1, page",
            "size=0, size",
            "size=101, size"})
    @DisplayName("Rejects an invalid list parameter, naming it")
    void rejectsAnInvalidListParameter(String query, String parameter) {
        assertRejected(list("alice", DemoData.ESTABLISHMENT_A, "?" + query), parameter);
    }

    @Test
    @DisplayName("A staff member starts their own task of today")
    void staffStartsTheirOwnTask() {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, ALICE, today, "TODO");

        assertThat(start("alice", DemoData.ESTABLISHMENT_A, taskId)).hasStatusOk()
                .bodyJson().isLenientlyEqualTo("""
                        { "id": %d, "status": "IN_PROGRESS", "doneAt": null, "assigneeId": %d }"""
                        .formatted(taskId, ALICE))
                .extractingPath("$.startedAt").isNotNull();
        assertThat(statusOf(taskId)).isEqualTo("IN_PROGRESS");
        assertThat(startedAtOf(taskId)).isNotNull();
    }

    @Test
    @DisplayName("A manager starts an unassigned task, which stays unassigned")
    void managerStartsAnUnassignedTask() {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, null, today, "TODO");

        assertThat(start("marc", DemoData.ESTABLISHMENT_A, taskId)).hasStatusOk()
                .bodyJson().isLenientlyEqualTo("""
                        { "status": "IN_PROGRESS", "assigneeId": null }""");
        assertThat(assigneeOf(taskId)).isNull();
    }

    @Test
    @DisplayName("An overdue task can still be started")
    void overdueTaskCanBeStarted() {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, ALICE, today.minusDays(1), "TODO");

        assertThat(start("alice", DemoData.ESTABLISHMENT_A, taskId)).hasStatusOk()
                .bodyJson().isLenientlyEqualTo("""
                        { "status": "IN_PROGRESS" }""");
    }

    @Test
    @DisplayName("A staff member cannot start a colleague's task")
    void staffCannotStartAColleaguesTask() {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, ALICE, today, "TODO");

        assertThat(start("bob", DemoData.ESTABLISHMENT_A, taskId)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(statusOf(taskId)).isEqualTo("TODO");
        assertThat(startedAtOf(taskId)).isNull();
    }

    @Test
    @DisplayName("A staff member cannot start an unassigned task")
    void staffCannotStartAnUnassignedTask() {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, null, today, "TODO");

        assertThat(start("alice", DemoData.ESTABLISHMENT_A, taskId)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(statusOf(taskId)).isEqualTo("TODO");
    }

    @Test
    @DisplayName("A task in progress cannot be started again")
    void taskInProgressCannotBeStartedAgain() {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, ALICE, today, "IN_PROGRESS");
        var startedAt = startedAtOf(taskId);

        assertThat(start("alice", DemoData.ESTABLISHMENT_A, taskId)).hasStatus(HttpStatus.CONFLICT)
                .bodyJson().hasPath("$.detail");
        assertThat(statusOf(taskId)).isEqualTo("IN_PROGRESS");
        assertThat(startedAtOf(taskId)).isEqualTo(startedAt);
    }

    @Test
    @DisplayName("A done task cannot be started again")
    void doneTaskCannotBeStarted() {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, ALICE, today, "DONE");

        assertThat(start("alice", DemoData.ESTABLISHMENT_A, taskId)).hasStatus(HttpStatus.CONFLICT)
                .bodyJson().hasPath("$.detail");
        assertThat(statusOf(taskId)).isEqualTo("DONE");
    }

    @Test
    @DisplayName("A task planned for tomorrow cannot be started today")
    void tomorrowsTaskCannotBeStartedToday() {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, ALICE, today.plusDays(1), "TODO");

        assertThat(start("alice", DemoData.ESTABLISHMENT_A, taskId)).hasStatus(HttpStatus.CONFLICT)
                .bodyJson().hasPath("$.detail");
        assertThat(statusOf(taskId)).isEqualTo("TODO");
        assertThat(startedAtOf(taskId)).isNull();
    }

    @Test
    @DisplayName("A manager cannot start a task of another establishment")
    void managerCannotStartATaskOfAnotherEstablishment() {
        var taskId = insertTask(DemoData.ESTABLISHMENT_B, ROOM_B01, CLAIRE, today, "TODO");

        assertThat(start("marc", DemoData.ESTABLISHMENT_A, taskId)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(statusOf(taskId)).isEqualTo("TODO");
    }

    @Test
    @DisplayName("Starting an unknown task is not found")
    void startingAnUnknownTaskIsNotFound() {
        assertThat(start("marc", DemoData.ESTABLISHMENT_A, 999999L)).hasStatus(HttpStatus.NOT_FOUND);
    }

    @Test
    @DisplayName("A staff member completes their own task in progress")
    void staffCompletesTheirOwnTask() {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, ALICE, today, "IN_PROGRESS");
        var startedAt = startedAtOf(taskId);

        assertThat(complete("alice", DemoData.ESTABLISHMENT_A, taskId)).hasStatusOk()
                .bodyJson().isLenientlyEqualTo("""
                        { "status": "DONE" }""")
                .extractingPath("$.doneAt").isNotNull();
        assertThat(statusOf(taskId)).isEqualTo("DONE");
        assertThat(startedAtOf(taskId)).isEqualTo(startedAt);
        assertThat(doneAtOf(taskId)).isNotNull();
    }

    @Test
    @DisplayName("A manager completes an employee's task, who stays the assignee")
    void managerCompletesAnEmployeesTask() {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, BOB, today, "IN_PROGRESS");

        assertThat(complete("marc", DemoData.ESTABLISHMENT_A, taskId)).hasStatusOk()
                .bodyJson().isLenientlyEqualTo("""
                        { "status": "DONE", "assigneeId": %d }""".formatted(BOB));
        assertThat(assigneeOf(taskId)).isEqualTo(BOB);
    }

    @Test
    @DisplayName("A staff member cannot complete a colleague's task")
    void staffCannotCompleteAColleaguesTask() {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, ALICE, today, "IN_PROGRESS");

        assertThat(complete("bob", DemoData.ESTABLISHMENT_A, taskId)).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(statusOf(taskId)).isEqualTo("IN_PROGRESS");
        assertThat(doneAtOf(taskId)).isNull();
    }

    @Test
    @DisplayName("A task never started cannot be completed")
    void taskNeverStartedCannotBeCompleted() {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, ALICE, today, "TODO");

        assertThat(complete("alice", DemoData.ESTABLISHMENT_A, taskId)).hasStatus(HttpStatus.CONFLICT)
                .bodyJson().hasPath("$.detail");
        assertThat(statusOf(taskId)).isEqualTo("TODO");
        assertThat(doneAtOf(taskId)).isNull();
    }

    @Test
    @DisplayName("A done task cannot be completed again")
    void doneTaskCannotBeCompletedAgain() {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, ALICE, today, "DONE");
        var doneAt = doneAtOf(taskId);

        assertThat(complete("marc", DemoData.ESTABLISHMENT_A, taskId)).hasStatus(HttpStatus.CONFLICT)
                .bodyJson().hasPath("$.detail");
        assertThat(statusOf(taskId)).isEqualTo("DONE");
        assertThat(doneAtOf(taskId)).isEqualTo(doneAt);
    }

    @Test
    @DisplayName("A staff member cannot complete a task of another establishment")
    void staffCannotCompleteATaskOfAnotherEstablishment() {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, ALICE, today, "IN_PROGRESS");

        assertThat(complete("claire", DemoData.ESTABLISHMENT_B, taskId)).hasStatus(HttpStatus.NOT_FOUND);
        assertThat(statusOf(taskId)).isEqualTo("IN_PROGRESS");
        assertThat(doneAtOf(taskId)).isNull();
    }

    @Test
    @DisplayName("A task started then completed reads as done, finished after it started")
    void startedThenCompletedTaskReadsAsDone() {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, ALICE, today, "TODO");
        assertThat(start("alice", DemoData.ESTABLISHMENT_A, taskId)).hasStatusOk();
        assertThat(complete("alice", DemoData.ESTABLISHMENT_A, taskId)).hasStatusOk();
        var startedAt = startedAtOf(taskId).toInstant();
        var doneAt = doneAtOf(taskId).toInstant();

        var json = assertThat(get("alice", DemoData.ESTABLISHMENT_A, taskId)).hasStatusOk().bodyJson();

        json.isLenientlyEqualTo("""
                { "status": "DONE" }""");
        json.extractingPath("$.startedAt").asString().isEqualTo(startedAt.toString());
        json.extractingPath("$.doneAt").asString().isEqualTo(doneAt.toString());
        assertThat(doneAt).isAfterOrEqualTo(startedAt);
    }

    @Test
    @DisplayName("Of two simultaneous starts of a task, only one succeeds")
    void onlyOneOfTwoSimultaneousStartsSucceeds() throws Exception {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, ALICE, today, "TODO");
        var release = new CountDownLatch(1);
        Callable<Integer> aliceStarts = () -> {
            release.await();
            return start("alice", DemoData.ESTABLISHMENT_A, taskId).getResponse().getStatus();
        };
        Callable<Integer> marcStarts = () -> {
            release.await();
            return start("marc", DemoData.ESTABLISHMENT_A, taskId).getResponse().getStatus();
        };

        List<Integer> statuses;
        try (var executor = Executors.newFixedThreadPool(2)) {
            var alice = executor.submit(aliceStarts);
            var marc = executor.submit(marcStarts);
            release.countDown();
            statuses = List.of(alice.get(), marc.get());
        }

        assertThat(statuses).containsExactlyInAnyOrder(200, 409);
        assertThat(statusOf(taskId)).isEqualTo("IN_PROGRESS");
        assertThat(jdbcTemplate.queryForObject("SELECT version FROM tasks WHERE id = ?", Long.class, taskId))
                .isOne();
    }

    private MvcTestResult plan(String username, Long establishmentId, String body) {
        return mvc.post().uri("/api/tasks")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + TestJwtFactory.token(username))
                .header(TenantFilter.ESTABLISHMENT_HEADER, establishmentId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body)
                .exchange();
    }

    private MvcTestResult assign(String username, Long establishmentId, long taskId, Long assigneeId) {
        return mvc.put().uri("/api/tasks/{id}/assignee", taskId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + TestJwtFactory.token(username))
                .header(TenantFilter.ESTABLISHMENT_HEADER, establishmentId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        { "assigneeId": %s }""".formatted(assigneeId))
                .exchange();
    }

    private MvcTestResult get(String username, Long establishmentId, long taskId) {
        return mvc.get().uri("/api/tasks/{id}", taskId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + TestJwtFactory.token(username))
                .header(TenantFilter.ESTABLISHMENT_HEADER, establishmentId)
                .exchange();
    }

    private MvcTestResult list(String username, Long establishmentId, String query) {
        return mvc.get().uri("/api/tasks" + query)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + TestJwtFactory.token(username))
                .header(TenantFilter.ESTABLISHMENT_HEADER, establishmentId)
                .exchange();
    }

    private MvcTestResult start(String username, Long establishmentId, long taskId) {
        return transition(username, establishmentId, taskId, "start");
    }

    private MvcTestResult complete(String username, Long establishmentId, long taskId) {
        return transition(username, establishmentId, taskId, "complete");
    }

    private MvcTestResult transition(String username, Long establishmentId, long taskId, String action) {
        return mvc.post().uri("/api/tasks/{id}/" + action, taskId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + TestJwtFactory.token(username))
                .header(TenantFilter.ESTABLISHMENT_HEADER, establishmentId)
                .exchange();
    }

    /** Checks a {@code 200 OK} page and returns an assertion on the ids of its tasks, in order. */
    private static ListAssert<Long> assertTaskIds(MvcTestResult result) {
        return assertThat(result).hasStatusOk()
                .bodyJson().extractingPath("$.content[*].id")
                .convertTo(InstanceOfAssertFactories.list(Long.class));
    }

    /** Checks a {@code 400 Bad Request} whose errors name the given field or parameter. */
    private static void assertRejected(MvcTestResult result, String field) {
        assertThat(result).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.errors")
                .convertTo(InstanceOfAssertFactories.list(String.class))
                .anyMatch(error -> error.startsWith(field + ": "));
    }

    /**
     * Inserts a task with the lifecycle timestamps its status requires: started an hour ago unless {@code TODO},
     * done now if {@code DONE}.
     */
    private long insertTask(Long establishmentId, Long roomId, Long assigneeId, LocalDate day, String status) {
        var now = OffsetDateTime.now(clock).truncatedTo(ChronoUnit.MICROS);
        var startedAt = "TODO".equals(status) ? null : now.minusHours(1);
        var doneAt = "DONE".equals(status) ? now : null;
        return jdbcTemplate.queryForObject("""
                INSERT INTO tasks (establishment_id, room_id, assignee_id, scheduled_on, status, created_at,
                                   started_at, done_at)
                VALUES (?, ?, ?, ?, ?, now(), ?, ?)
                RETURNING id""", Long.class, establishmentId, roomId, assigneeId, day, status, startedAt, doneAt);
    }

    private Long assigneeOf(long taskId) {
        return jdbcTemplate.queryForObject("SELECT assignee_id FROM tasks WHERE id = ?", Long.class, taskId);
    }

    private String statusOf(long taskId) {
        return jdbcTemplate.queryForObject("SELECT status FROM tasks WHERE id = ?", String.class, taskId);
    }

    private OffsetDateTime startedAtOf(long taskId) {
        return jdbcTemplate.queryForObject("SELECT started_at FROM tasks WHERE id = ?", OffsetDateTime.class,
                taskId);
    }

    private OffsetDateTime doneAtOf(long taskId) {
        return jdbcTemplate.queryForObject("SELECT done_at FROM tasks WHERE id = ?", OffsetDateTime.class, taskId);
    }

    private int taskCount() {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM tasks", Integer.class);
    }
}
