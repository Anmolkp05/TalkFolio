package com.talkfolio.mcp;

import com.talkfolio.support.TestcontainersConfiguration;
import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.time.Duration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * The closest thing to "Claude talking to TalkFolio": a real MCP client (the official
 * MCP Java SDK) connects over HTTP to the real server, exactly like claude.ai will,
 * using the ?api_key= URL that the claude.ai connector uses.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
class McpProtocolTest {

    private static final String API_KEY = "test-key-0123456789abcdef";

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void clean() {
        jdbc.execute("TRUNCATE entries, users RESTART IDENTITY CASCADE");
        jdbc.update("INSERT INTO users (username, name) VALUES ('anmol', 'Anmol')");
    }

    private McpSyncClient client(String endpoint) {
        var transport = HttpClientStreamableHttpTransport.builder("http://localhost:" + port)
                .endpoint(endpoint)
                .build();
        return McpClient.sync(transport).requestTimeout(Duration.ofSeconds(10)).build();
    }

    @Test
    void claudeStyleConnectionListsAllEightTools() {
        try (McpSyncClient mcp = client("/mcp?api_key=" + API_KEY)) {
            McpSchema.InitializeResult init = mcp.initialize();
            assertThat(init.serverInfo().name()).isEqualTo("talkfolio");

            assertThat(mcp.listTools().tools())
                    .extracting(McpSchema.Tool::name)
                    .containsExactlyInAnyOrder("add_entry", "list_entries", "get_entry",
                            "update_entry", "complete_task", "delete_entry", "get_profile", "update_profile");
        }
    }

    @Test
    void deleteToolIsMarkedDestructiveSoClaudeAsksFirst() {
        try (McpSyncClient mcp = client("/mcp?api_key=" + API_KEY)) {
            mcp.initialize();
            McpSchema.Tool delete = mcp.listTools().tools().stream()
                    .filter(t -> t.name().equals("delete_entry")).findFirst().orElseThrow();
            assertThat(delete.annotations().destructiveHint()).isTrue();
        }
    }

    @Test
    void addEntryOverMcpShowsUpOnThePublicApi() {
        try (McpSyncClient mcp = client("/mcp?api_key=" + API_KEY)) {
            mcp.initialize();
            McpSchema.CallToolResult result = mcp.callTool(new McpSchema.CallToolRequest("add_entry", Map.of(
                    "type", "PROJECT", "title", "Added by Claude", "isPublic", true, "tags", java.util.List.of("MCP"))));

            assertThat(result.isError()).isNotEqualTo(Boolean.TRUE);
        }
        assertThat(jdbc.queryForObject(
                "SELECT title FROM entries WHERE is_public AND 'mcp' = ANY(tags)", String.class))
                .isEqualTo("Added by Claude");
    }

    @Test
    void badToolInputComesBackAsAToolErrorNotACrash() {
        try (McpSyncClient mcp = client("/mcp?api_key=" + API_KEY)) {
            mcp.initialize();
            McpSchema.CallToolResult result = mcp.callTool(new McpSchema.CallToolRequest("add_entry", Map.of(
                    "type", "PROJECT", "title", "x", "entryDate", "tomorrow")));

            assertThat(result.isError()).isTrue();
            assertThat(result.content().toString()).contains("entryDate");
        }
        assertThat(jdbc.queryForObject("SELECT count(*) FROM entries", Integer.class)).isZero();
    }

    @Test
    void updateProfileOverMcpAcceptsNestedLists() {
        try (McpSyncClient mcp = client("/mcp?api_key=" + API_KEY)) {
            mcp.initialize();
            McpSchema.CallToolResult result = mcp.callTool(new McpSchema.CallToolRequest("update_profile", Map.of(
                    "headline", "Java backend developer",
                    "skills", java.util.List.of(Map.of("category", "Backend", "items", java.util.List.of("Spring Boot"))),
                    "education", java.util.List.of(Map.of("institution", "Uni", "score", "7.99/10")))));
            assertThat(result.isError()).as(result.content().toString()).isNotEqualTo(Boolean.TRUE);
        }
        assertThat(jdbc.queryForObject("SELECT profile->'skills'->0->>'category' FROM users", String.class))
                .isEqualTo("Backend");
    }

    @Test
    void connectionWithoutKeyIsRefused() {
        try (McpSyncClient mcp = client("/mcp")) {
            assertThatThrownBy(mcp::initialize).isInstanceOf(RuntimeException.class);
        }
    }

    @Test
    void connectionWithWrongKeyIsRefused() {
        try (McpSyncClient mcp = client("/mcp?api_key=wrong-key-0123456789")) {
            assertThatThrownBy(mcp::initialize).isInstanceOf(RuntimeException.class);
        }
    }
}
