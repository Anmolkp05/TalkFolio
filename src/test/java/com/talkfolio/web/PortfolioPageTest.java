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

    private void insertWithExtra(long userId, String title, String extraJson) {
        jdbc.update("INSERT INTO entries (user_id, type, title, is_public, extra) VALUES (?, 'PROJECT', ?, true, ?::jsonb)",
                userId, title, extraJson);
    }

    @Test
    void featuredProjectsComeFirst() throws Exception {
        long id = createOwner();
        insertWithExtra(id, "Older featured", "{\"featured\": true}");
        insertWithExtra(id, "Newer normal", "{}");
        String html = mvc.perform(get("/")).andReturn().getResponse().getContentAsString();
        org.assertj.core.api.Assertions.assertThat(html.indexOf("Older featured"))
                .isPositive()
                .isLessThan(html.indexOf("Newer normal"));
    }

    @Test
    void unsafeExtraLinksAreNeverRendered() throws Exception {
        long id = createOwner();
        // Written straight to the DB (skipping validation) to prove the template filters bad schemes itself.
        insertWithExtra(id, "Links test", """
                {"links": [{"label": "Good", "url": "https://example.com/demo"},
                           {"label": "Evil", "url": "javascript:alert(1)"},
                           {"label": "Data", "url": "data:text/html,<b>x</b>"}]}""");
        mvc.perform(get("/"))
                .andExpect(content().string(containsString("href=\"https://example.com/demo\"")))
                .andExpect(content().string(not(containsString("javascript:alert"))))
                .andExpect(content().string(not(containsString("data:text/html"))));
    }

    @Test
    void unsafeProfileLinksAreNeverRendered() throws Exception {
        long id = createOwner();
        jdbc.update("UPDATE users SET profile = ?::jsonb WHERE id = ?", """
                {"links": [{"label": "GitHub", "url": "https://github.com/Anmolkp05"},
                           {"label": "Bad", "url": "javascript:alert(2)"}]}""", id);
        mvc.perform(get("/"))
                .andExpect(content().string(containsString("href=\"https://github.com/Anmolkp05\"")))
                .andExpect(content().string(not(containsString("javascript:alert"))));
    }

    @Test
    void profileSectionsRenderWhenFilled() throws Exception {
        long id = createOwner();
        jdbc.update("UPDATE users SET profile = ?::jsonb WHERE id = ?", """
                {"about": "I build backends.", "location": "Assam, India",
                 "email": "me@example.com", "availability": "Open to internships",
                 "education": [{"institution": "Test University", "score": "CGPA 8.1 / 10"}],
                 "skills": [{"category": "Languages", "items": ["Java", "SQL"]}],
                 "highlights": [{"value": "180+", "label": "Tests"}]}""", id);
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("I build backends.")))
                .andExpect(content().string(containsString("Assam, India")))
                .andExpect(content().string(containsString("mailto:me@example.com")))
                .andExpect(content().string(containsString("Open to internships")))
                .andExpect(content().string(containsString("Test University")))
                .andExpect(content().string(containsString("CGPA 8.1 / 10")))
                .andExpect(content().string(containsString("Languages")))
                .andExpect(content().string(containsString("180+")));
    }

    @Test
    void emptyProfileStillRendersWithoutErrors() throws Exception {
        createOwner(); // profile = {} by default: every optional section must simply be hidden
        mvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(not(containsString("04 / Education"))))
                .andExpect(content().string(not(containsString("mailto:"))));
    }

    @Test
    void onlyTheNewestLearningsAreShown() throws Exception {
        long id = createOwner();
        for (int i = 1; i <= PortfolioController.RECENT_LEARNINGS + 2; i++) {
            jdbc.update("INSERT INTO entries (user_id, type, title, is_public, entry_date) VALUES (?, 'LEARNING', ?, true, current_date - ?)",
                    id, "Learning-" + i + "-end", i);
        }
        mvc.perform(get("/"))
                .andExpect(content().string(containsString("Learning-1-end")))
                .andExpect(content().string(containsString("Learning-" + PortfolioController.RECENT_LEARNINGS + "-end")))
                .andExpect(content().string(not(containsString("Learning-" + (PortfolioController.RECENT_LEARNINGS + 1) + "-end"))));
    }

    @Test
    void staticAssetsArePublic() throws Exception {
        mvc.perform(get("/js/portfolio.js")).andExpect(status().isOk());
        mvc.perform(get("/images/favicon.svg")).andExpect(status().isOk());
        mvc.perform(get("/fonts/instrument-serif.woff2")).andExpect(status().isOk());
    }

    @Test
    void achievementsShowALabelInsteadOfADate() throws Exception {
        long id = createOwner();
        jdbc.update("INSERT INTO entries (user_id, type, title, is_public, entry_date, tags) VALUES (?, 'ACHIEVEMENT', 'Java cert', true, DATE '2025-08-01', ARRAY['java','certificate'])", id);
        jdbc.update("INSERT INTO entries (user_id, type, title, is_public, entry_date) VALUES (?, 'ACHIEVEMENT', 'Hackathon', true, DATE '2024-03-01')", id);
        mvc.perform(get("/"))
                .andExpect(content().string(containsString("Certificate")))
                .andExpect(content().string(containsString(">Achievement<")))
                .andExpect(content().string(not(containsString("Aug 2025"))))
                .andExpect(content().string(not(containsString("Mar 2024"))));
    }

    @Test
    void profileLinksAppearInFindMeOnlineAndContact() throws Exception {
        long id = createOwner();
        jdbc.update("UPDATE users SET profile = ?::jsonb WHERE id = ?", """
                {"email": "me@example.com",
                 "links": [{"label": "LinkedIn", "url": "https://linkedin.com/in/someone"}]}""", id);
        String html = mvc.perform(get("/")).andReturn().getResponse().getContentAsString();
        org.assertj.core.api.Assertions.assertThat(html)
                .contains("Find me online")
                .contains("linkedin.com")
                .contains("href=\"#contact\"");
        // About + Find me online + Contact = the LinkedIn link shows 3 times
        org.assertj.core.api.Assertions.assertThat(html.split("href=\"https://linkedin.com/in/someone\"", -1).length - 1).isEqualTo(3);
    }
}
