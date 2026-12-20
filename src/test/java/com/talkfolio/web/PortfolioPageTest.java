package com.talkfolio.web;

import com.talkfolio.support.IntegrationTest;
import org.junit.jupiter.api.Test;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** The public portfolio page: open to everyone, shows only public entries, and is safe against XSS. */
class PortfolioPageTest extends IntegrationTest {

    private void insert(long userId, String type, String title, boolean isPublic, String link) {
        jdbc.update("INSERT INTO entries (user_id, type, title, is_public, link) VALUES (?, ?, ?, ?, ?)",
                userId, type, title, isPublic, link);
    }

    @Test
    void homepageIsPublicAndShowsTheOwner() throws Exception {
        createOwner();
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("text/html"))
                .andExpect(content().string(containsString("Test anmol")));
    }

    @Test
    void showsOnlyPublicEntries() throws Exception {
        long id = createOwner();
        insert(id, "PROJECT", "Visible project", true, null);
        insert(id, "PROJECT", "Hidden project", false, null);
        insert(id, "TASK", "Private todo", false, null);
        insert(id, "ACHIEVEMENT", "Hackathon win", true, null);

        mvc.perform(get("/"))
                .andExpect(content().string(containsString("Visible project")))
                .andExpect(content().string(containsString("Hackathon win")))
                .andExpect(content().string(not(containsString("Hidden project"))))
                .andExpect(content().string(not(containsString("Private todo"))));
    }

    @Test
    void neverShowsOtherUsersEntries() throws Exception {
        createOwner();
        long ravi = createUser("ravi");
        insert(ravi, "PROJECT", "Ravi's project", true, null);
        mvc.perform(get("/")).andExpect(content().string(not(containsString("Ravi's project"))));
    }

    @Test
    void textIsHtmlEscapedSoScriptsCannotRun() throws Exception {
        long id = createOwner();
        // Inserted straight into the database, skipping validation, to prove the page itself is safe.
        insert(id, "PROJECT", "<script>alert('xss')</script>", true, null);
        mvc.perform(get("/"))
                .andExpect(content().string(not(containsString("<script>alert"))))
                .andExpect(content().string(containsString("&lt;script&gt;")));
    }

    @Test
    void securityHeadersAreSet() throws Exception {
        createOwner();
        mvc.perform(get("/"))
                .andExpect(header().string("Content-Security-Policy", containsString("script-src 'self'")))
                .andExpect(header().string("Content-Security-Policy", containsString("frame-ancestors 'none'")))
                .andExpect(header().string("X-Content-Type-Options", "nosniff"))
                .andExpect(header().string("X-Frame-Options", "DENY"))
                .andExpect(header().exists("Referrer-Policy"));
    }

    @Test
    void securityHeadersAreSetEvenOnA401() throws Exception {
        mvc.perform(get("/api/users/anmol"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().exists("Content-Security-Policy"));
    }

    @Test
    void externalLinksOpenSafely() throws Exception {
        long id = createOwner();
        insert(id, "PROJECT", "Linked", true, "https://github.com/Anmolkp05/TalkFolio");
        mvc.perform(get("/"))
                .andExpect(content().string(containsString("href=\"https://github.com/Anmolkp05/TalkFolio\"")))
                .andExpect(content().string(containsString("rel=\"noopener noreferrer\"")));
    }

    @Test
    void emptyPortfolioShowsAFriendlyMessage() throws Exception {
        createOwner();
        mvc.perform(get("/")).andExpect(content().string(containsString("Nothing here yet")));
    }

    @Test
    void stylesheetIsPublic() throws Exception {
        mvc.perform(get("/css/portfolio.css")).andExpect(status().isOk());
    }

    @Test
    void missingOwnerIsA404NotA500() throws Exception {
        mvc.perform(get("/")).andExpect(status().isNotFound());
    }
}
