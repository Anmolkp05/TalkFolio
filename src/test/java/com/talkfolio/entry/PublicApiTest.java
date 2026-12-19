package com.talkfolio.entry;

import com.talkfolio.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** The public API is what the portfolio website and visitors see. Its golden rule: private stays private. */
class PublicApiTest extends IntegrationTest {

    @BeforeEach
    void seed() {
        long anmol = createOwner();
        insert(anmol, "PROJECT", "Public project", true);
        insert(anmol, "PROJECT", "Secret project", false);
        insert(anmol, "TASK", "Private todo", false);
        insert(anmol, "ACHIEVEMENT", "Hackathon win", true);
        long ravi = createUser("ravi");
        insert(ravi, "PROJECT", "Ravi's public project", true);
    }

    private void insert(long userId, String type, String title, boolean isPublic) {
        jdbc.update("INSERT INTO entries (user_id, type, title, is_public) VALUES (?, ?, ?, ?)", userId, type, title, isPublic);
    }

    @Test
    void showsOnlyPublicEntriesWithoutAnyKey() throws Exception {
        mvc.perform(get("/api/public/anmol/entries"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(2)))
                .andExpect(jsonPath("$[*].title", containsInAnyOrder("Public project", "Hackathon win")))
                .andExpect(jsonPath("$[*].isPublic", everyItem(is(true))));
    }

    @Test
    void typeFilterStillHidesPrivateEntries() throws Exception {
        mvc.perform(get("/api/public/anmol/entries?type=PROJECT"))
                .andExpect(jsonPath("$[*].title", contains("Public project")));
        mvc.perform(get("/api/public/anmol/entries?type=TASK"))
                .andExpect(jsonPath("$", empty()));
    }

    @Test
    void neverMixesUsers() throws Exception {
        mvc.perform(get("/api/public/ravi/entries"))
                .andExpect(jsonPath("$[*].title", contains("Ravi's public project")));
    }

    @Test
    void unknownUserIs404() throws Exception {
        mvc.perform(get("/api/public/nobody/entries")).andExpect(status().isNotFound());
    }

    @Test
    void publicApiIsReadOnly() throws Exception {
        // No key is needed for /api/public, so it must not accept writes at all.
        mvc.perform(post("/api/public/anmol/entries").contentType("application/json")
                        .content("{\"type\":\"PROJECT\",\"title\":\"spam\"}"))
                .andExpect(status().isMethodNotAllowed());
        mvc.perform(delete("/api/public/anmol/entries/1")).andExpect(status().is4xxClientError());
        Integer count = jdbc.queryForObject("SELECT count(*) FROM entries", Integer.class);
        org.assertj.core.api.Assertions.assertThat(count).isEqualTo(5);
    }
}
