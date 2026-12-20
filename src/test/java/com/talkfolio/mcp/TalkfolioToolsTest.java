package com.talkfolio.mcp;

import com.talkfolio.common.BadRequestException;
import com.talkfolio.common.NotFoundException;
import com.talkfolio.entry.EntryDtos.EntryResponse;
import com.talkfolio.entry.EntryType;
import com.talkfolio.entry.TaskStatus;
import com.talkfolio.support.IntegrationTest;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.time.LocalDate;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Tests each of the 6 MCP tools as plain Java methods (the same methods Claude ends up calling),
 * against the real database. McpProtocolTest checks the network/protocol part separately.
 */
class TalkfolioToolsTest extends IntegrationTest {

    @Autowired
    TalkfolioTools tools;

    @BeforeEach
    void setUp() {
        createOwner();
    }

    private EntryResponse addProject(String title) {
        return tools.addEntry(EntryType.PROJECT, title, null, null, null, true, null, null, null, null, null);
    }

    @Test
    void addEntryCreatesAnEntryForTheOwner() {
        EntryResponse e = tools.addEntry(EntryType.LEARNING, "Learned Dijkstra", "Using a priority queue",
                "https://example.com/notes", List.of("DSA", "graphs"), true, "2026-12-18", null, null, null, null);

        assertThat(e.id()).isPositive();
        assertThat(e.tags()).containsExactly("dsa", "graphs");
        assertThat(e.entryDate()).isEqualTo(LocalDate.of(2026, 12, 18));
        assertThat(e.isPublic()).isTrue();
        Long owner = jdbc.queryForObject("SELECT u.id FROM users u JOIN entries e ON e.user_id = u.id WHERE e.id = ?",
                Long.class, e.id());
        assertThat(jdbc.queryForObject("SELECT username FROM users WHERE id = ?", String.class, owner)).isEqualTo(OWNER);
    }

    @Test
    void addEntryDefaultsToPrivateAndToday() {
        EntryResponse e = tools.addEntry(EntryType.TASK, "Revise trees", null, null, null, null, null, null, null, null, null);
        assertThat(e.isPublic()).isFalse();
        assertThat(e.entryDate()).isEqualTo(LocalDate.now());
        assertThat(e.status()).isEqualTo(TaskStatus.TODO);
    }

    @Test
    void addEntryRejectsMissingTypeOrTitle() {
        assertThatThrownBy(() -> tools.addEntry(null, "x", null, null, null, null, null, null, null, null, null))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> tools.addEntry(EntryType.PROJECT, "  ", null, null, null, null, null, null, null, null, null))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void addEntryRejectsBadDateWithAHelpfulMessage() {
        assertThatThrownBy(() -> tools.addEntry(EntryType.PROJECT, "x", null, null, null, null, "18/12/2026", null, null, null, null))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("2026-12-19");
    }

    @Test
    void toolsAreValidatedLikeTheRestApi() {
        // Before the service-layer validation fix, this reached the database and failed with a 500.
        assertThatThrownBy(() -> tools.addEntry(EntryType.PROJECT, "a".repeat(201), null, null, null, null, null, null, null, null, null))
                .isInstanceOf(ConstraintViolationException.class)
                .hasMessageContaining("title");
        assertThatThrownBy(() -> tools.addEntry(EntryType.PROJECT, "x", null, "javascript:alert(1)", null, true, null, null, null, null, null))
                .isInstanceOf(ConstraintViolationException.class)
                .hasMessageContaining("link");
    }

    @Test
    void listEntriesFiltersByTypeAndStatus() {
        addProject("P1");
        EntryResponse t1 = tools.addEntry(EntryType.TASK, "T1", null, null, null, null, null, null, null, null, null);
        tools.addEntry(EntryType.TASK, "T2", null, null, null, null, null, null, null, null, null);
        tools.completeTask(t1.id());

        assertThat(tools.listEntries(null, null)).hasSize(3);
        assertThat(tools.listEntries(EntryType.PROJECT, null)).extracting(EntryResponse::title).containsExactly("P1");
        assertThat(tools.listEntries(EntryType.TASK, TaskStatus.TODO)).extracting(EntryResponse::title).containsExactly("T2");
        assertThat(tools.listEntries(EntryType.TASK, TaskStatus.DONE)).extracting(EntryResponse::title).containsExactly("T1");
    }

    @Test
    void getEntryReturnsOneOrNotFound() {
        EntryResponse p = addProject("P");
        assertThat(tools.getEntry(p.id()).title()).isEqualTo("P");
        assertThatThrownBy(() -> tools.getEntry(99999L)).isInstanceOf(NotFoundException.class);
    }

    @Test
    void updateEntryChangesOnlyTheFieldsSent() {
        EntryResponse p = tools.addEntry(EntryType.PROJECT, "Old", "desc", "https://a.com", List.of("java"),
                true, "2026-01-01", null, null, null, null);

        EntryResponse u = tools.updateEntry(p.id(), "New", null, null, null, null, null, null, null, null, null);

        assertThat(u.title()).isEqualTo("New");
        assertThat(u.description()).isEqualTo("desc");
        assertThat(u.link()).isEqualTo("https://a.com");
        assertThat(u.tags()).containsExactly("java");
        assertThat(u.isPublic()).isTrue();
        assertThat(u.entryDate()).isEqualTo(LocalDate.of(2026, 1, 1));
    }

    @Test
    void updateEntryCanHideAnEntry() {
        EntryResponse p = addProject("P");
        assertThat(tools.updateEntry(p.id(), null, null, null, null, false, null, null, null, null, null).isPublic()).isFalse();
    }

    @Test
    void updateEntryIsValidated() {
        EntryResponse p = addProject("P");
        assertThatThrownBy(() -> tools.updateEntry(p.id(), "", null, null, null, null, null, null, null, null, null))
                .isInstanceOf(ConstraintViolationException.class);
        assertThatThrownBy(() -> tools.updateEntry(p.id(), null, null, null, null, null, null, TaskStatus.DONE, null, null, null))
                .isInstanceOf(BadRequestException.class);
    }

    @Test
    void completeTaskMarksDoneButOnlyForTasks() {
        EntryResponse t = tools.addEntry(EntryType.TASK, "T", null, null, null, null, null, null, null, null, null);
        assertThat(tools.completeTask(t.id()).status()).isEqualTo(TaskStatus.DONE);
        assertThat(tools.completeTask(t.id()).status()).isEqualTo(TaskStatus.DONE); // safe to repeat

        EntryResponse p = addProject("P");
        assertThatThrownBy(() -> tools.completeTask(p.id()))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("only TASK");
    }

    @Test
    void deleteEntryRemovesIt() {
        EntryResponse p = addProject("P");
        assertThat(tools.deleteEntry(p.id())).contains(String.valueOf(p.id()));
        assertThatThrownBy(() -> tools.getEntry(p.id())).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> tools.deleteEntry(p.id())).isInstanceOf(NotFoundException.class);
    }

    @Test
    void toolsCanNeverReachAnotherUsersEntries() {
        long ravi = createUser("ravi");
        Long raviEntry = jdbc.queryForObject(
                "INSERT INTO entries (user_id, type, title) VALUES (?, 'TASK', 'ravi only') RETURNING id", Long.class, ravi);

        assertThatThrownBy(() -> tools.getEntry(raviEntry)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> tools.updateEntry(raviEntry, "hacked", null, null, null, null, null, null, null, null, null))
                .isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> tools.completeTask(raviEntry)).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> tools.deleteEntry(raviEntry)).isInstanceOf(NotFoundException.class);
        assertThat(tools.listEntries(null, null)).isEmpty();
        assertThat(jdbc.queryForObject("SELECT title FROM entries WHERE id = ?", String.class, raviEntry)).isEqualTo("ravi only");
    }
}
