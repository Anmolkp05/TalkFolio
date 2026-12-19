package com.talkfolio.security;

import com.talkfolio.support.TestcontainersConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.io.OutputStream;
import java.net.Socket;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Regression test for a real bug found in the Step 2 filter.
 *
 * The old filter compared the RAW url text with "/mcp". Attackers can write the same
 * path in disguise ("/mcp;x=1", "/%6Dcp") and the old filter let them in WITHOUT a key.
 *
 * This test starts the real Tomcat server on a random port and sends hand-written
 * HTTP requests over a socket (normal HTTP clients would "clean up" the URL for us,
 * hiding the bug). Every disguised path must be rejected (401) or not found (404),
 * never succeed.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(TestcontainersConfiguration.class)
@ActiveProfiles("test")
class PathBypassTest {

    private static final String MCP_INITIALIZE = """
            {"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-06-18",\
            "capabilities":{},"clientInfo":{"name":"attacker","version":"1"}}}""";
    private static final String CREATE_USER = "{\"username\":\"evil\",\"name\":\"Evil\"}";

    @LocalServerPort
    int port;

    @Autowired
    JdbcTemplate jdbc;

    @BeforeEach
    void clean() {
        jdbc.execute("TRUNCATE entries, users RESTART IDENTITY CASCADE");
    }

    @ParameterizedTest(name = "POST {0} without key is blocked")
    @ValueSource(strings = {"/mcp", "/mcp;x=1", "/mcp;jsessionid=abc", "/%6Dcp", "/%6dcp",
            "/mcp/", "/./mcp", "/api/public/../../mcp", "//mcp", "/MCP"})
    void disguisedMcpPathsAreBlocked(String path) throws Exception {
        int status = rawStatus("POST", path, MCP_INITIALIZE);
        assertThat(status).isIn(400, 401, 404);
    }

    @ParameterizedTest(name = "POST {0} without key is blocked")
    @ValueSource(strings = {"/api/users", "/api;x/users", "/api/users;x=1", "/api/%75sers",
            "/api/public/../users", "/api/public/%2E%2E/users", "//api/users", "/api/./users"})
    void disguisedOwnerApiPathsAreBlocked(String path) throws Exception {
        int status = rawStatus("POST", path, CREATE_USER);
        assertThat(status).isIn(400, 401, 404);
        Integer users = jdbc.queryForObject("SELECT count(*) FROM users", Integer.class);
        assertThat(users).as("no user may be created without the key").isZero();
    }

    /** Sends a hand-written HTTP/1.1 request and returns the status code. */
    private int rawStatus(String method, String path, String body) throws Exception {
        byte[] bodyBytes = body.getBytes(StandardCharsets.UTF_8);
        String head = method + " " + path + " HTTP/1.1\r\n"
                + "Host: localhost\r\n"
                + "Connection: close\r\n"
                + "Content-Type: application/json\r\n"
                + "Accept: application/json, text/event-stream\r\n"
                + "Content-Length: " + bodyBytes.length + "\r\n\r\n";
        try (Socket socket = new Socket("localhost", port)) {
            OutputStream out = socket.getOutputStream();
            out.write(head.getBytes(StandardCharsets.US_ASCII));
            out.write(bodyBytes);
            out.flush();
            String response = new String(socket.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            // First line looks like: "HTTP/1.1 401 "
            return Integer.parseInt(response.split(" ")[1]);
        }
    }
}
