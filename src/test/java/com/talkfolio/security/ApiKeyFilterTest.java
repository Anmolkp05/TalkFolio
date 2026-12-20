package com.talkfolio.security;

import jakarta.servlet.http.HttpServletResponse;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for the API key filter: no Spring, no database, runs in milliseconds.
 * We build fake requests (MockHttpServletRequest), pass them through the filter,
 * and check whether the request was let through or got a 401.
 */
class ApiKeyFilterTest {

    private static final String KEY = "correct-key-0123456789";
    private final ApiKeyFilter filter = new ApiKeyFilter(KEY);

    /** Runs one request through the filter. Returns the response; chain.getRequest() != null means "let through". */
    private Result run(MockHttpServletRequest request) throws Exception {
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(request, response, chain);
        return new Result(response, chain.getRequest() != null);
    }

    private record Result(MockHttpServletResponse response, boolean passed) {}

    /** A request as Tomcat would hand it to us: servletPath holds the cleaned-up path. */
    private static MockHttpServletRequest request(String method, String path) {
        MockHttpServletRequest r = new MockHttpServletRequest(method, path);
        r.setServletPath(path);
        return r;
    }

    @Nested
    class StartupChecks {

        @ParameterizedTest(name = "rejects key [{0}]")
        @NullAndEmptySource
        @ValueSource(strings = {"   ", "short", "fifteen-chars-x", "    padded-short    "})
        void refusesToStartWithMissingOrShortKey(String badKey) {
            assertThatThrownBy(() -> new ApiKeyFilter(badKey))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("TALKFOLIO_API_KEY");
        }

        @Test
        void acceptsKeyOfExactlyMinimumLength() {
            new ApiKeyFilter("a".repeat(ApiKeyFilter.MIN_KEY_LENGTH)); // must not throw
        }
    }

    @Nested
    class AcceptedKeyFormats {

        @Test
        void bearerHeader() throws Exception {
            MockHttpServletRequest r = request("POST", "/mcp");
            r.addHeader("Authorization", "Bearer " + KEY);
            assertThat(run(r).passed()).isTrue();
        }

        @Test
        void bearerWordIsCaseInsensitive() throws Exception {
            MockHttpServletRequest r = request("POST", "/mcp");
            r.addHeader("Authorization", "bearer " + KEY);
            assertThat(run(r).passed()).isTrue();
        }

        @Test
        void xApiKeyHeader() throws Exception {
            MockHttpServletRequest r = request("GET", "/api/users/anmol");
            r.addHeader("X-API-Key", KEY);
            assertThat(run(r).passed()).isTrue();
        }

        @Test
        void queryParameterForClaudeConnectors() throws Exception {
            MockHttpServletRequest r = request("POST", "/mcp");
            r.setParameter("api_key", KEY);
            assertThat(run(r).passed()).isTrue();
        }
    }

    @Nested
    class RejectedRequests {

        @Test
        void noKeyAtAll() throws Exception {
            Result result = run(request("POST", "/mcp"));
            assertThat(result.passed()).isFalse();
            assertThat(result.response().getStatus()).isEqualTo(HttpServletResponse.SC_UNAUTHORIZED);
            assertThat(result.response().getContentAsString()).contains("Missing or wrong API key");
            assertThat(result.response().getHeader("WWW-Authenticate")).isEqualTo("Bearer");
        }

        @ParameterizedTest(name = "rejects [{0}]")
        @ValueSource(strings = {
                "wrong-key-0123456789xx",          // same length, different value
                "correct-key-012345678",           // the real key minus its last character
                "correct-key-0123456789X",         // the real key plus one character
                "CORRECT-KEY-0123456789",          // keys are case sensitive
                ""})
        void wrongKeyInBearerHeader(String wrongKey) throws Exception {
            MockHttpServletRequest r = request("POST", "/mcp");
            r.addHeader("Authorization", "Bearer " + wrongKey);
            assertThat(run(r).passed()).isFalse();
        }

        @Test
        void basicAuthIsNotAccepted() throws Exception {
            MockHttpServletRequest r = request("POST", "/mcp");
            r.addHeader("Authorization", "Basic " + KEY);
            assertThat(run(r).passed()).isFalse();
        }

        @Test
        void wrongKeyInQuery() throws Exception {
            MockHttpServletRequest r = request("POST", "/mcp");
            r.setParameter("api_key", "nope-nope-nope-nope");
            assertThat(run(r).passed()).isFalse();
        }

        @Test
        void unknownPathsAreLockedByDefault() throws Exception {
            // Deny by default: a path nobody planned for still needs the key.
            assertThat(run(request("GET", "/some/new/endpoint")).passed()).isFalse();
            assertThat(run(request("GET", "/actuator/env")).passed()).isFalse();
        }
    }

    @Nested
    class PublicPaths {

        @ParameterizedTest(name = "{0} is public")
        @ValueSource(strings = {"/", "/favicon.ico", "/css/portfolio.css", "/api/public", "/api/public/anmol/entries", "/actuator/health", "/actuator/health/liveness", "/error"})
        void openWithoutKey(String path) throws Exception {
            assertThat(run(request("GET", path)).passed()).isTrue();
        }

        @ParameterizedTest(name = "{0} is NOT public")
        @ValueSource(strings = {"/api/publicity", "/api/public-secret", "/api", "/api/users/anmol/entries", "/errors", "/actuator/healthx", "/actuator/env", "/cssx", "/favicon.ico/x", "/mcp"})
        void lookalikePathsAreNotPublic(String path) throws Exception {
            // "/api/publicity" starts with the TEXT "/api/public" but is a different path.
            assertThat(run(request("GET", path)).passed()).isFalse();
        }

        @Test
        void corsPreflightPasses() throws Exception {
            assertThat(run(request("OPTIONS", "/mcp")).passed()).isTrue();
        }
    }

    @Nested
    class PathNormalization {

        @Test
        void usesTomcatsCleanedPathNotTheRawUri() {
            // Raw URI "/%6Dcp;x=1" is what the client typed; Tomcat decodes it to servletPath "/mcp".
            MockHttpServletRequest r = new MockHttpServletRequest("POST", "/%6Dcp;x=1");
            r.setServletPath("/mcp");
            assertThat(ApiKeyFilter.normalizedPath(r)).isEqualTo("/mcp");
        }

        @Test
        void joinsServletPathAndPathInfo() {
            MockHttpServletRequest r = new MockHttpServletRequest("GET", "/app/api/public/x");
            r.setServletPath("/api");
            r.setPathInfo("/public/x");
            assertThat(ApiKeyFilter.normalizedPath(r)).isEqualTo("/api/public/x");
        }

        @Test
        void emptyPathBecomesRoot() {
            MockHttpServletRequest r = new MockHttpServletRequest("GET", "");
            r.setServletPath("");
            assertThat(ApiKeyFilter.normalizedPath(r)).isEqualTo("/");
        }
    }
}
