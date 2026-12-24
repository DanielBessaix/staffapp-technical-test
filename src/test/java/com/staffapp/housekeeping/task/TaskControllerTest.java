package com.staffapp.housekeeping.task;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.containsInAnyOrder;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.hasItem;
import static org.hamcrest.Matchers.is;
import static org.hamcrest.Matchers.matchesPattern;
import static org.hamcrest.Matchers.nullValue;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.staffapp.housekeeping.DemoData;
import com.staffapp.housekeeping.TestJwtFactory;
import com.staffapp.housekeeping.TestcontainersConfiguration;
import com.staffapp.housekeeping.tenant.TenantFilter;
import java.time.Clock;
import java.time.LocalDate;
import java.util.Arrays;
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
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockMvcRequestBuilders;

@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
class TaskControllerTest {

    private static final long ALICE = 1L;
    private static final long BOB = 2L;
    private static final long MARC = 3L;
    private static final long CLAIRE = 4L;
    private static final long ROOM_B01 = 11L;

    @Autowired
    private MockMvc mockMvc;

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
    void managerPlansAnUnassignedTask() throws Exception {
        plan("marc", DemoData.ESTABLISHMENT_A, """
                { "roomId": 1, "date": "%s", "comment": "check the terrace" }""".formatted(today))
                .andExpect(status().isCreated())
                .andExpect(header().string(HttpHeaders.LOCATION, matchesPattern("/api/tasks/\\d+")))
                .andExpect(jsonPath("$.roomId").value(1))
                .andExpect(jsonPath("$.roomNumber").value("A01"))
                .andExpect(jsonPath("$.date").value(today.toString()))
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.assigneeId").value(nullValue()))
                .andExpect(jsonPath("$.comment").value("check the terrace"))
                .andExpect(jsonPath("$.createdAt").exists());
    }

    @Test
    @DisplayName("A manager plans a task and assigns it right away")
    void managerPlansAndAssignsATask() throws Exception {
        plan("marc", DemoData.ESTABLISHMENT_A, """
                { "roomId": 2, "date": "%s", "assigneeId": %d }""".formatted(today.plusDays(1), ALICE))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.assigneeId").value(ALICE))
                .andExpect(jsonPath("$.assigneeFirstName").value("Alice"));
    }

    @Test
    @DisplayName("A manager can assign a task to himself")
    void managerAssignsATaskToHimself() throws Exception {
        plan("marc", DemoData.ESTABLISHMENT_A, """
                { "roomId": 3, "date": "%s", "assigneeId": %d }""".formatted(today, MARC))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.assigneeId").value(MARC));
    }

    @Test
    @DisplayName("A staff member cannot plan a task")
    void staffCannotPlanATask() throws Exception {
        plan("alice", DemoData.ESTABLISHMENT_A, """
                { "roomId": 1, "date": "%s" }""".formatted(today))
                .andExpect(status().isForbidden());

        assertThat(taskCount()).isZero();
    }

    @Test
    @DisplayName("Rejects a task without a date")
    void rejectsATaskWithoutADate() throws Exception {
        plan("marc", DemoData.ESTABLISHMENT_A, """
                { "roomId": 1 }""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasItem(startsWith("date: "))));
    }

    @Test
    @DisplayName("Rejects a task without a room")
    void rejectsATaskWithoutARoom() throws Exception {
        plan("marc", DemoData.ESTABLISHMENT_A, """
                { "date": "%s" }""".formatted(today))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasItem(startsWith("roomId: "))));
    }

    @Test
    @DisplayName("Rejects a malformed date")
    void rejectsAMalformedDate() throws Exception {
        plan("marc", DemoData.ESTABLISHMENT_A, """
                { "roomId": 1, "date": "2026-13-45" }""")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasItem(startsWith("date: "))));
    }

    @Test
    @DisplayName("Rejects a date in the past")
    void rejectsADateInThePast() throws Exception {
        plan("marc", DemoData.ESTABLISHMENT_A, """
                { "roomId": 1, "date": "%s" }""".formatted(today.minusDays(1)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasItem(startsWith("date: "))));

        assertThat(taskCount()).isZero();
    }

    @Test
    @DisplayName("Rejects a comment over 500 characters")
    void rejectsACommentOver500Characters() throws Exception {
        plan("marc", DemoData.ESTABLISHMENT_A, """
                { "roomId": 1, "date": "%s", "comment": "%s" }""".formatted(today, "x".repeat(501)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasItem(startsWith("comment: "))));
    }

    @Test
    @DisplayName("A room of another establishment is not found")
    void roomOfAnotherEstablishmentIsNotFound() throws Exception {
        plan("marc", DemoData.ESTABLISHMENT_A, """
                { "roomId": %d, "date": "%s" }""".formatted(ROOM_B01, today))
                .andExpect(status().isNotFound());

        assertThat(taskCount()).isZero();
    }

    @Test
    @DisplayName("An unknown room is not found")
    void unknownRoomIsNotFound() throws Exception {
        plan("marc", DemoData.ESTABLISHMENT_A, """
                { "roomId": 999999, "date": "%s" }""".formatted(today))
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("An assignee of another establishment is not found")
    void assigneeOfAnotherEstablishmentIsNotFound() throws Exception {
        plan("marc", DemoData.ESTABLISHMENT_A, """
                { "roomId": 1, "date": "%s", "assigneeId": %d }""".formatted(today, CLAIRE))
                .andExpect(status().isNotFound());

        assertThat(taskCount()).isZero();
    }

    @Test
    @DisplayName("Rejects a second open task on the same room and day")
    void rejectsADuplicateOpenTask() throws Exception {
        var body = """
                { "roomId": 4, "date": "%s" }""".formatted(today);
        plan("marc", DemoData.ESTABLISHMENT_A, body).andExpect(status().isCreated());

        plan("marc", DemoData.ESTABLISHMENT_A, body)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").exists());

        assertThat(taskCount()).isOne();
    }

    @Test
    @DisplayName("Plans the same room on another day")
    void plansTheSameRoomOnAnotherDay() throws Exception {
        plan("marc", DemoData.ESTABLISHMENT_A, """
                { "roomId": 4, "date": "%s" }""".formatted(today)).andExpect(status().isCreated());

        plan("marc", DemoData.ESTABLISHMENT_A, """
                { "roomId": 4, "date": "%s" }""".formatted(today.plusDays(1)))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("Plans a room again on a day its previous task is done")
    void plansARoomAlongsideADoneTask() throws Exception {
        jdbcTemplate.update("""
                INSERT INTO tasks (establishment_id, room_id, scheduled_on, status, created_at)
                VALUES (1, 4, ?, 'DONE', now())""", today);

        plan("marc", DemoData.ESTABLISHMENT_A, """
                { "roomId": 4, "date": "%s" }""".formatted(today))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("A manager assigns an unassigned task")
    void managerAssignsAnUnassignedTask() throws Exception {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, null, "TODO");

        assign("marc", DemoData.ESTABLISHMENT_A, taskId, BOB)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(taskId))
                .andExpect(jsonPath("$.assigneeId").value(BOB))
                .andExpect(jsonPath("$.assigneeFirstName").value("Bob"));

        assertThat(assigneeOf(taskId)).isEqualTo(BOB);
    }

    @Test
    @DisplayName("A manager reassigns a task to another employee")
    void managerReassignsATask() throws Exception {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, BOB, "TODO");

        assign("marc", DemoData.ESTABLISHMENT_A, taskId, ALICE)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeId").value(ALICE));

        assertThat(assigneeOf(taskId)).isEqualTo(ALICE);
    }

    @Test
    @DisplayName("A manager unassigns a task")
    void managerUnassignsATask() throws Exception {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, BOB, "TODO");

        assign("marc", DemoData.ESTABLISHMENT_A, taskId, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeId").value(nullValue()));

        assertThat(assigneeOf(taskId)).isNull();
    }

    @Test
    @DisplayName("A staff member cannot change the assignee")
    void staffCannotAssignATask() throws Exception {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, BOB, "TODO");

        assign("alice", DemoData.ESTABLISHMENT_A, taskId, ALICE)
                .andExpect(status().isForbidden());

        assertThat(assigneeOf(taskId)).isEqualTo(BOB);
    }

    @Test
    @DisplayName("A task of another establishment cannot be assigned")
    void taskOfAnotherEstablishmentCannotBeAssigned() throws Exception {
        var taskId = insertTask(DemoData.ESTABLISHMENT_B, ROOM_B01, CLAIRE, "TODO");

        assign("marc", DemoData.ESTABLISHMENT_A, taskId, BOB)
                .andExpect(status().isNotFound());

        assertThat(assigneeOf(taskId)).isEqualTo(CLAIRE);
    }

    @Test
    @DisplayName("An assignee of another establishment is not found when assigning")
    void assigneeOfAnotherEstablishmentCannotBeAssigned() throws Exception {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, BOB, "TODO");

        assign("marc", DemoData.ESTABLISHMENT_A, taskId, CLAIRE)
                .andExpect(status().isNotFound());

        assertThat(assigneeOf(taskId)).isEqualTo(BOB);
    }

    @Test
    @DisplayName("A task in progress cannot be reassigned")
    void taskInProgressCannotBeReassigned() throws Exception {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, BOB, "IN_PROGRESS");

        assign("marc", DemoData.ESTABLISHMENT_A, taskId, ALICE)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").exists());

        assertThat(assigneeOf(taskId)).isEqualTo(BOB);
    }

    @Test
    @DisplayName("A staff member reads a task of their establishment")
    void staffReadsATaskOfTheirEstablishment() throws Exception {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, BOB, "TODO");

        get("alice", DemoData.ESTABLISHMENT_A, taskId)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(taskId))
                .andExpect(jsonPath("$.roomId").value(5))
                .andExpect(jsonPath("$.roomNumber").value("A05"))
                .andExpect(jsonPath("$.date").value(today.toString()))
                .andExpect(jsonPath("$.status").value("TODO"))
                .andExpect(jsonPath("$.assigneeId").value(BOB))
                .andExpect(jsonPath("$.assigneeFirstName").value("Bob"))
                .andExpect(jsonPath("$.createdAt").exists());
    }

    @Test
    @DisplayName("A task of another establishment is hidden")
    void taskOfAnotherEstablishmentIsHidden() throws Exception {
        var taskId = insertTask(DemoData.ESTABLISHMENT_A, 5L, BOB, "TODO");

        get("claire", DemoData.ESTABLISHMENT_B, taskId)
                .andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("A staff member lists the tasks of their establishment only")
    void staffListsTheTasksOfTheirEstablishment() throws Exception {
        var todo = insertTask(DemoData.ESTABLISHMENT_A, 5L, BOB, today, "TODO");
        var doneYesterday = insertTask(DemoData.ESTABLISHMENT_A, 6L, null, today.minusDays(1), "DONE");
        insertTask(DemoData.ESTABLISHMENT_B, ROOM_B01, CLAIRE, today, "TODO");

        list("alice", DemoData.ESTABLISHMENT_A, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", containsInAnyOrder(ids(todo, doneYesterday))))
                .andExpect(jsonPath("$.totalElements").value(2))
                .andExpect(jsonPath("$.content[0].id").value(todo))
                .andExpect(jsonPath("$.content[0].roomId").value(5))
                .andExpect(jsonPath("$.content[0].roomNumber").value("A05"))
                .andExpect(jsonPath("$.content[0].date").value(today.toString()))
                .andExpect(jsonPath("$.content[0].status").value("TODO"))
                .andExpect(jsonPath("$.content[0].assigneeId").value(BOB))
                .andExpect(jsonPath("$.content[0].assigneeFirstName").value("Bob"))
                .andExpect(jsonPath("$.content[0].createdAt").exists());
    }

    @Test
    @DisplayName("A manager lists the tasks of their establishment only")
    void managerListsTheTasksOfTheirEstablishment() throws Exception {
        var todo = insertTask(DemoData.ESTABLISHMENT_A, 5L, BOB, today, "TODO");
        insertTask(DemoData.ESTABLISHMENT_B, ROOM_B01, CLAIRE, today, "TODO");

        list("marc", DemoData.ESTABLISHMENT_A, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", contains(ids(todo))))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    @DisplayName("Tasks of another establishment are never listed, with or without filters")
    void tasksOfAnotherEstablishmentAreNeverListed() throws Exception {
        var ownTask = insertTask(DemoData.ESTABLISHMENT_A, 5L, BOB, today, "IN_PROGRESS");
        insertTask(DemoData.ESTABLISHMENT_B, ROOM_B01, CLAIRE, today, "IN_PROGRESS");
        insertTask(DemoData.ESTABLISHMENT_B, 12L, null, today, "TODO");

        for (var query : new String[] {"", "?date=" + today, "?status=IN_PROGRESS", "?status=TODO"}) {
            list("alice", DemoData.ESTABLISHMENT_A, query)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.content[*].id", everyItem(is(Math.toIntExact(ownTask)))));
        }
    }

    @Test
    @DisplayName("Listing with the header of another establishment is forbidden")
    void listingWithTheHeaderOfAnotherEstablishmentIsForbidden() throws Exception {
        insertTask(DemoData.ESTABLISHMENT_B, ROOM_B01, CLAIRE, today, "TODO");

        list("alice", DemoData.ESTABLISHMENT_B, "")
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("Listing the tasks requires authentication")
    void listingRequiresAuthentication() throws Exception {
        mockMvc.perform(MockMvcRequestBuilders.get("/api/tasks")
                        .header(TenantFilter.ESTABLISHMENT_HEADER, DemoData.ESTABLISHMENT_A))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("The date filter keeps the tasks of that day only")
    void dateFilterKeepsTheTasksOfThatDay() throws Exception {
        var todayTask = insertTask(DemoData.ESTABLISHMENT_A, 1L, null, today, "TODO");
        var todayDone = insertTask(DemoData.ESTABLISHMENT_A, 2L, null, today, "DONE");
        insertTask(DemoData.ESTABLISHMENT_A, 1L, null, today.plusDays(1), "TODO");
        insertTask(DemoData.ESTABLISHMENT_A, 1L, null, today.minusDays(1), "DONE");

        list("alice", DemoData.ESTABLISHMENT_A, "?date=" + today)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", containsInAnyOrder(ids(todayTask, todayDone))))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    @DisplayName("The status filter keeps the tasks with that status, whatever their day")
    void statusFilterKeepsTheTasksWithThatStatusAcrossDays() throws Exception {
        var yesterdayInProgress = insertTask(DemoData.ESTABLISHMENT_A, 1L, BOB, today.minusDays(1), "IN_PROGRESS");
        var todayInProgress = insertTask(DemoData.ESTABLISHMENT_A, 2L, ALICE, today, "IN_PROGRESS");
        insertTask(DemoData.ESTABLISHMENT_A, 3L, null, today, "TODO");
        insertTask(DemoData.ESTABLISHMENT_A, 4L, null, today, "DONE");

        list("alice", DemoData.ESTABLISHMENT_A, "?status=IN_PROGRESS")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id",
                        containsInAnyOrder(ids(yesterdayInProgress, todayInProgress))))
                .andExpect(jsonPath("$.totalElements").value(2));
    }

    @Test
    @DisplayName("The date and status filters combine")
    void dateAndStatusFiltersCombine() throws Exception {
        var todayTodo = insertTask(DemoData.ESTABLISHMENT_A, 1L, null, today, "TODO");
        insertTask(DemoData.ESTABLISHMENT_A, 2L, null, today, "DONE");
        insertTask(DemoData.ESTABLISHMENT_A, 1L, null, today.plusDays(1), "TODO");

        list("alice", DemoData.ESTABLISHMENT_A, "?date=" + today + "&status=TODO")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", contains(ids(todayTodo))))
                .andExpect(jsonPath("$.totalElements").value(1));
    }

    @Test
    @DisplayName("Without filter, every task of the establishment is listed, whatever its day or status")
    void withoutFilterEveryTaskIsListed() throws Exception {
        var yesterdayDone = insertTask(DemoData.ESTABLISHMENT_A, 1L, null, today.minusDays(1), "DONE");
        var todayInProgress = insertTask(DemoData.ESTABLISHMENT_A, 2L, null, today, "IN_PROGRESS");
        var tomorrowTodo = insertTask(DemoData.ESTABLISHMENT_A, 3L, null, today.plusDays(1), "TODO");

        list("alice", DemoData.ESTABLISHMENT_A, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id",
                        containsInAnyOrder(ids(yesterdayDone, todayInProgress, tomorrowTodo))))
                .andExpect(jsonPath("$.totalElements").value(3));
    }

    @Test
    @DisplayName("Tasks are listed most recent day first, then by room number")
    void tasksAreSortedByDayThenRoomNumber() throws Exception {
        var room2Today = insertTask(DemoData.ESTABLISHMENT_A, 2L, null, today, "TODO");
        var room1Today = insertTask(DemoData.ESTABLISHMENT_A, 1L, null, today, "TODO");
        var room1Tomorrow = insertTask(DemoData.ESTABLISHMENT_A, 1L, null, today.plusDays(1), "TODO");

        list("alice", DemoData.ESTABLISHMENT_A, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", contains(ids(room1Tomorrow, room1Today, room2Today))));
    }

    @Test
    @DisplayName("The second page holds the tasks after the first one, with the totals")
    void secondPageHoldsTheRemainingTasks() throws Exception {
        insertTask(DemoData.ESTABLISHMENT_A, 1L, null, today, "TODO");
        insertTask(DemoData.ESTABLISHMENT_A, 2L, null, today, "TODO");
        var third = insertTask(DemoData.ESTABLISHMENT_A, 3L, null, today, "TODO");

        list("alice", DemoData.ESTABLISHMENT_A, "?page=1&size=2")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.content[*].id", contains(ids(third))))
                .andExpect(jsonPath("$.page").value(1))
                .andExpect(jsonPath("$.size").value(2))
                .andExpect(jsonPath("$.totalElements").value(3))
                .andExpect(jsonPath("$.totalPages").value(2));
    }

    @Test
    @DisplayName("Without page and size, the first page of 50 tasks is returned")
    void defaultPageIsTheFirstOf50() throws Exception {
        list("alice", DemoData.ESTABLISHMENT_A, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.page").value(0))
                .andExpect(jsonPath("$.size").value(50));
    }

    @ParameterizedTest(name = "Rejects {0}")
    @CsvSource({
            "status=CLEAN, status",
            "date=24-12-2026, date",
            "page=-1, page",
            "size=0, size",
            "size=101, size"})
    @DisplayName("Rejects an invalid list parameter, naming it")
    void rejectsAnInvalidListParameter(String query, String parameter) throws Exception {
        list("alice", DemoData.ESTABLISHMENT_A, "?" + query)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors", hasItem(startsWith(parameter + ": "))));
    }

    private ResultActions plan(String username, Long establishmentId, String body) throws Exception {
        return mockMvc.perform(post("/api/tasks")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + TestJwtFactory.token(username))
                .header(TenantFilter.ESTABLISHMENT_HEADER, establishmentId)
                .contentType(MediaType.APPLICATION_JSON)
                .content(body));
    }

    private ResultActions assign(String username, Long establishmentId, long taskId, Long assigneeId)
            throws Exception {
        return mockMvc.perform(put("/api/tasks/{id}/assignee", taskId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + TestJwtFactory.token(username))
                .header(TenantFilter.ESTABLISHMENT_HEADER, establishmentId)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        { "assigneeId": %s }""".formatted(assigneeId)));
    }

    private ResultActions get(String username, Long establishmentId, long taskId) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.get("/api/tasks/{id}", taskId)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + TestJwtFactory.token(username))
                .header(TenantFilter.ESTABLISHMENT_HEADER, establishmentId));
    }

    private ResultActions list(String username, Long establishmentId, String query) throws Exception {
        return mockMvc.perform(MockMvcRequestBuilders.get("/api/tasks" + query)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + TestJwtFactory.token(username))
                .header(TenantFilter.ESTABLISHMENT_HEADER, establishmentId));
    }

    private long insertTask(Long establishmentId, Long roomId, Long assigneeId, String status) {
        return insertTask(establishmentId, roomId, assigneeId, today, status);
    }

    private long insertTask(Long establishmentId, Long roomId, Long assigneeId, LocalDate day, String status) {
        return jdbcTemplate.queryForObject("""
                INSERT INTO tasks (establishment_id, room_id, assignee_id, scheduled_on, status, created_at)
                VALUES (?, ?, ?, ?, ?, now())
                RETURNING id""", Long.class, establishmentId, roomId, assigneeId, day, status);
    }

    /** JsonPath reads small numbers as integers. */
    private static Integer[] ids(long... ids) {
        return Arrays.stream(ids).mapToObj(Math::toIntExact).toArray(Integer[]::new);
    }

    private Long assigneeOf(long taskId) {
        return jdbcTemplate.queryForObject("SELECT assignee_id FROM tasks WHERE id = ?", Long.class, taskId);
    }

    private int taskCount() {
        return jdbcTemplate.queryForObject("SELECT count(*) FROM tasks", Integer.class);
    }
}
