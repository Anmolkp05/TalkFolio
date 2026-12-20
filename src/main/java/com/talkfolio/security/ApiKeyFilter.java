package com.talkfolio.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

/**
 * A simple "password at the door" for the app.
 *
 * Every request passes through this filter BEFORE it reaches a controller or the
 * MCP endpoint. If the request needs the key and doesn't carry the right one, we
 * answer 401 Unauthorized and the request goes no further.
 *
 * DENY BY DEFAULT: every path needs the key, except a short allow-list of public
 * paths (PUBLIC_PATHS). This is safer than listing the protected paths, because a
 * new endpoint someone adds later is protected automatically, and any trick that
 * makes a URL "look different" (see normalizedPath) can only make it MORE locked,
 * never less.
 *
 * The key can be sent in any of these 3 ways:
 *   1. Header  "Authorization: Bearer <key>"   (standard, use this in Postman / MCP Inspector)
 *   2. Header  "X-API-Key: <key>"
 *   3. Query   "?api_key=<key>"                (needed for claude.ai custom connectors, which
 *                                                can't send custom headers, only a URL)
 *
 * The key itself comes from the TALKFOLIO_API_KEY environment variable, never from code.
 * In Step 4 (many users) this gets replaced with proper OAuth login.
 */
@Component
public class ApiKeyFilter extends OncePerRequestFilter {

    static final int MIN_KEY_LENGTH = 16;

    /**
     * Paths anyone may open without the key. Each entry matches itself and
     * everything below it: "/api/public" matches "/api/public/anmol/entries".
     */
    static final List<String> PUBLIC_PATHS = List.of(
            "/api/public",       // read-only public API (only public entries)
            "/actuator/health",  // "are you alive?" checks from Render and the keep-awake pinger
            "/css",              // portfolio styles
            "/js",               // portfolio scripts
            "/images",           // portfolio images
            "/fonts",            // self-hosted fonts
            "/error"             // Spring's error page, so errors render as JSON, not 401
    );

    /** Exact paths (not prefixes) anyone may open. "/" must be exact, or it would match everything. */
    static final List<String> PUBLIC_EXACT_PATHS = List.of(
            "/",                 // the portfolio homepage
            "/favicon.ico"
    );

    private final byte[] expectedKey;

    public ApiKeyFilter(@Value("${talkfolio.api-key}") String apiKey) {
        // Fail fast: refuse to start without a real key, so we can never go online unprotected.
        if (apiKey == null || apiKey.isBlank() || apiKey.strip().length() < MIN_KEY_LENGTH) {
            throw new IllegalStateException("Set the TALKFOLIO_API_KEY environment variable to a random string of at least "
                    + MIN_KEY_LENGTH + " characters");
        }
        this.expectedKey = apiKey.strip().getBytes(StandardCharsets.UTF_8);
    }

    /** Return true = this filter does NOT run for the request (it is allowed through). */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        // CORS "preflight" checks from browsers (used by MCP Inspector) never carry the key.
        // They only ask "may I call you?", they can't read or change any data.
        boolean isPreflight = "OPTIONS".equalsIgnoreCase(request.getMethod());
        return isPreflight || isPublic(normalizedPath(request));
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String provided = extractKey(request);
        if (provided != null && matches(provided)) {
            chain.doFilter(request, response); // correct key: continue to the controller / MCP server
            return;
        }
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType("application/json");
        response.setHeader("WWW-Authenticate", "Bearer");
        response.getWriter().write("{\"status\":401,\"detail\":\"Missing or wrong API key\"}");
    }

    /**
     * The path the app will REALLY route to, after the web server cleaned it up.
     *
     * Why not request.getRequestURI()? That is the raw text the client typed, and
     * clients can disguise a path:  "/mcp;x=1" or "/%6Dcp" both reach the /mcp
     * endpoint, yet neither equals "/mcp" as text. An earlier version of this
     * filter compared the raw text and could be bypassed exactly like that.
     *
     * getServletPath() + getPathInfo() is the version Tomcat already decoded
     * (%6D -> m), normalised (removes "/./" and "/../") and stripped of ";params".
     */
    static String normalizedPath(HttpServletRequest request) {
        String servletPath = request.getServletPath() == null ? "" : request.getServletPath();
        String pathInfo = request.getPathInfo() == null ? "" : request.getPathInfo();
        String path = servletPath + pathInfo;
        return path.isEmpty() ? "/" : path;
    }

    static boolean isPublic(String path) {
        if (PUBLIC_EXACT_PATHS.contains(path)) {
            return true;
        }
        for (String publicPath : PUBLIC_PATHS) {
            if (path.equals(publicPath) || path.startsWith(publicPath + "/")) {
                return true;
            }
        }
        return false;
    }

    private static String extractKey(HttpServletRequest request) {
        String auth = request.getHeader("Authorization");
        if (auth != null && auth.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return auth.substring(7).strip();
        }
        String header = request.getHeader("X-API-Key");
        if (header != null) {
            return header.strip();
        }
        return request.getParameter("api_key");
    }

    /**
     * MessageDigest.isEqual compares in "constant time": it always checks every byte.
     * A normal String.equals stops at the first wrong character, and an attacker could
     * measure that tiny time difference to guess the key one character at a time.
     */
    private boolean matches(String provided) {
        return MessageDigest.isEqual(expectedKey, provided.getBytes(StandardCharsets.UTF_8));
    }
}
