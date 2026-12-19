package com.talkfolio.support;

import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Base class for tests that need the whole app plus a real database.
 *
 * - @SpringBootTest starts the full application context (all beans, Flyway, MCP server).
 * - @AutoConfigureMockMvc gives us MockMvc: we "call" endpoints in memory, no network.
 * - The Testcontainers config supplies a throwaway PostgreSQL.
 * - Spring caches this context, so the app (and Postgres) start only once for all tests.
 *
 * Every test starts from empty tables (see cleanDatabase), so tests can't affect
 * each other, whatever order they run in.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
public abstract class IntegrationTest {

    /** Same value as talkfolio.api-key in application-test.properties. */
    protected static final String API_KEY = "test-key-0123456789abcdef";
    protected static final String OWNER = "anmol";

    @Autowired
    protected MockMvc mvc;

    @Autowired
    protected JdbcTemplate jdbc;

    @BeforeEach
    void cleanDatabase() {
        // TRUNCATE empties the tables; RESTART IDENTITY resets ids to 1; CASCADE handles the foreign key.
        jdbc.execute("TRUNCATE entries, users RESTART IDENTITY CASCADE");
    }

    /** Inserts the owner user directly in SQL, so tests don't depend on the user API. */
    protected long createOwner() {
        return createUser(OWNER);
    }

    protected long createUser(String username) {
        return jdbc.queryForObject(
                "INSERT INTO users (username, name, headline) VALUES (?, ?, ?) RETURNING id",
                Long.class, username, "Test " + username, "Tester");
    }
}
