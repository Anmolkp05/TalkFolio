package com.talkfolio.user;

import com.talkfolio.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class ProfileApiTest extends IntegrationTest {

    private static final String FULL = """
            {"name":"Anmol K","headline":"Java backend developer","about":"I build APIs.",
             "location":"Assam, India","email":"me@example.com","availability":"Open to internships",
             "links":[{"label":"GitHub","url":"https://github.com/x"}],
             "education":[{"institution":"Uni","degree":"B.Tech CSE","period":"2024 - 2028","score":"CGPA 7.99/10"}],
             "skills":[{"category":"Backend","items":["Spring Boot","PostgreSQL"]}],
             "highlights":[{"value":"150+","label":"DSA problems solved"}]}""";

    @BeforeEach
    void setUp() {
        createOwner();
    }

    private ResultActions patchProfile(String json) throws Exception {
        return mvc.perform(patch("/api/users/anmol/profile").header("Authorization", "Bearer " + API_KEY)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void newUserHasAnEmptyProfileWithEmptyLists() throws Exception {
        mvc.perform(get("/api/public/anmol/profile"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.profile.skills", empty()))
                .andExpect(jsonPath("$.profile.education", empty()))
                .andExpect(jsonPath("$.profile.about").doesNotExist());
    }

    @Test
    void savesAndReturnsAFullProfile() throws Exception {
        patchProfile(FULL).andExpect(status().isOk());
        mvc.perform(get("/api/public/anmol/profile"))
                .andExpect(jsonPath("$.name").value("Anmol K"))
                .andExpect(jsonPath("$.headline").value("Java backend developer"))
                .andExpect(jsonPath("$.profile.education[0].score").value("CGPA 7.99/10"))
                .andExpect(jsonPath("$.profile.skills[0].items", contains("Spring Boot", "PostgreSQL")))
                .andExpect(jsonPath("$.profile.highlights[0].value").value("150+"))
                .andExpect(jsonPath("$.profile.links[0].url").value("https://github.com/x"));
    }

    @Test
    void partialUpdateKeepsEverythingElse() throws Exception {
        patchProfile(FULL);
        patchProfile("{\"about\":\"New about\"}").andExpect(status().isOk());
        mvc.perform(get("/api/public/anmol/profile"))
                .andExpect(jsonPath("$.profile.about").value("New about"))
                .andExpect(jsonPath("$.profile.skills", hasSize(1)))
                .andExpect(jsonPath("$.headline").value("Java backend developer"));
    }

    @Test
    void sentListReplacesAndEmptyStringClears() throws Exception {
        patchProfile(FULL);
        patchProfile("{\"skills\":[],\"location\":\"\"}");
        mvc.perform(get("/api/public/anmol/profile"))
                .andExpect(jsonPath("$.profile.skills", empty()))
                .andExpect(jsonPath("$.profile.location").doesNotExist());
    }

    @ParameterizedTest(name = "rejects {0}")
    @ValueSource(strings = {
            "{\"email\":\"not-an-email\"}",
            "{\"name\":\"\"}",
            "{\"links\":[{\"label\":\"x\",\"url\":\"javascript:alert(1)\"}]}",
            "{\"links\":[{\"label\":\"\",\"url\":\"https://ok.com\"}]}",
            "{\"education\":[{\"degree\":\"no institution\"}]}",
            "{\"skills\":[{\"category\":\"Backend\",\"items\":[\"\"]}]}",
            "{\"highlights\":[{\"value\":\"1\"}]}"})
    void rejectsInvalidProfiles(String json) throws Exception {
        patchProfile(json).andExpect(status().isBadRequest());
    }

    @Test
    void editingNeedsTheKeyButReadingDoesNot() throws Exception {
        mvc.perform(patch("/api/users/anmol/profile").contentType(MediaType.APPLICATION_JSON).content("{\"about\":\"hacked\"}"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/public/anmol/profile")).andExpect(status().isOk())
                .andExpect(jsonPath("$.profile.about").doesNotExist());
    }

    @Test
    void unknownUserIs404() throws Exception {
        mvc.perform(get("/api/public/ghost/profile")).andExpect(status().isNotFound());
    }
}
