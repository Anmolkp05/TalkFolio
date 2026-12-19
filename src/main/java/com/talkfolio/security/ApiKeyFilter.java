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

/**
 * A simple "password at the door" for the app.
 *
 * Every request passes through this filter BEFORE it reaches a controller or the
 * MCP endpoint. If the request is for a protected path and doesn't carry the right
 * API key, we answer 401 Unauthorized and the request goes no further.
 *
 * Protected: /mcp (Claude) and /api/users/** (owner API: create, edit, delete).
 * Open:      /api/public/** (your portfolio website reads this, anyone may see it).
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

    private final byte[] expectedKey;

    public ApiKeyFilter(@Value("${talkfolio.api-key}") String apiKey) {
        // Fail fast: refuse to start without a real key, so we can never go online unprotected.
        if (apiKey == null || apiKey.isBlank() || apiKey.length() < 16) {
            throw new IllegalStateException(
                    "Set the TALKFOLIO_API_KEY environment variable to a random string of at least 16 characters");
        }
        this.expectedKey = apiKey.getBytes(StandardCharsets.UTF_8);
    }

    /** Return true = this filter does NOT run for the request (it is allowed through). */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        String path = request.getRequestURI();
        boolean isProtected = path.equals("/mcp") || path.startsWith("/mcp/") || path.startsWith("/api/users");
        // CORS "preflight" checks from browsers (used by MCP Inspector) never carry the key.
        boolean isPreflight = "OPTIONS".equalsIgnoreCase(request.getMethod());
        return !isProtected || isPreflight;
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
        response.getWriter().write("{\"status\":401,\"detail\":\"Missing or wrong API key\"}");
    }

    private static String extractKey(HttpServletRequest request) {
        String auth = request.getHeader("Authorization");
        if (auth != null && auth.regionMatches(true, 0, "Bearer ", 0, 7)) {
            return auth.substring(7).trim();
        }
        String header = request.getHeader("X-API-Key");
        if (header != null) {
            return header.trim();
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
