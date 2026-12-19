package com.talkfolio.security;

import com.talkfolio.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** The API key rules, checked through the full app (filter + controllers + database). */
class SecurityIntegrationTest extends IntegrationTest {

    @BeforeEach
    void setUp() {
        createOwner();
    }

    @Test
    void ownerApiNeedsTheKey() throws Exception {
        mvc.perform(get("/api/users/anmol/entries"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().string("WWW-Authenticate", "Bearer"))
                .andExpect(jsonPath("$.detail").value("Missing or wrong API key"));
        mvc.perform(get("/api/users/anmol/entries").header("Authorization", "Bearer wrong-wrong-wrong-wrong"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void ownerApiAcceptsAllThreeKeyFormats() throws Exception {
        mvc.perform(get("/api/users/anmol/entries").header("Authorization", "Bearer " + API_KEY)).andExpect(status().isOk());
        mvc.perform(get("/api/users/anmol/entries").header("X-API-Key", API_KEY)).andExpect(status().isOk());
        mvc.perform(get("/api/users/anmol/entries").param("api_key", API_KEY)).andExpect(status().isOk());
    }

    @Test
    void writesWithoutKeyChangeNothing() throws Exception {
        mvc.perform(post("/api/users/anmol/entries").contentType("application/json")
                        .content("{\"type\":\"PROJECT\",\"title\":\"sneaky\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/users").contentType("application/json")
                        .content("{\"username\":\"evil\",\"name\":\"Evil\"}"))
                .andExpect(status().isUnauthorized());
        org.assertj.core.api.Assertions.assertThat(
                jdbc.queryForObject("SELECT count(*) FROM entries", Integer.class)).isZero();
        org.assertj.core.api.Assertions.assertThat(
                jdbc.queryForObject("SELECT count(*) FROM users", Integer.class)).isEqualTo(1);
    }

    @Test
    void mcpEndpointNeedsTheKey() throws Exception {
        mvc.perform(post("/mcp").contentType("application/json").content("{}"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void publicApiIsOpen() throws Exception {
        mvc.perform(get("/api/public/anmol/entries")).andExpect(status().isOk());
    }

    @Test
    void unknownPathsNeedTheKeyToo() throws Exception {
        // Deny by default: without a key you can't even learn whether a path exists.
        mvc.perform(get("/admin")).andExpect(status().isUnauthorized());
        mvc.perform(get("/admin").header("Authorization", "Bearer " + API_KEY))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("404")));
    }
}
