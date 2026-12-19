package com.talkfolio.user;

import com.talkfolio.support.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

class UserApiTest extends IntegrationTest {

    private ResultActions create(String json) throws Exception {
        return mvc.perform(post("/api/users").header("Authorization", "Bearer " + API_KEY)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void createsAndReadsAUser() throws Exception {
        create("{\"username\":\"anmol\",\"name\":\"Anmol\",\"headline\":\"B.Tech CSE\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNumber())
                .andExpect(jsonPath("$.username").value("anmol"));
        mvc.perform(get("/api/users/anmol").header("Authorization", "Bearer " + API_KEY))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headline").value("B.Tech CSE"));
    }

    @Test
    void duplicateUsernameIsA409Conflict() throws Exception {
        create("{\"username\":\"anmol\",\"name\":\"Anmol\"}").andExpect(status().isCreated());
        create("{\"username\":\"anmol\",\"name\":\"Someone else\"}")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("Username 'anmol' is already taken"));
    }

    @ParameterizedTest(name = "username [{0}] is rejected")
    @ValueSource(strings = {"", "ab", "Anmol", "an mol", "anmol!", "../admin", "an.mol",
            "a234567890123456789012345678901234567890x"})
    void rejectsUnsafeUsernames(String username) throws Exception {
        // Usernames appear in URLs (/u/anmol), so only a-z, 0-9, _ and - are allowed.
        create("{\"username\":\"" + username + "\",\"name\":\"X\"}").andExpect(status().isBadRequest());
    }

    @Test
    void nameIsRequired() throws Exception {
        create("{\"username\":\"anmol\"}").andExpect(status().isBadRequest());
    }

    @Test
    void unknownUserIs404() throws Exception {
        mvc.perform(get("/api/users/ghost").header("Authorization", "Bearer " + API_KEY))
                .andExpect(status().isNotFound());
    }
}
