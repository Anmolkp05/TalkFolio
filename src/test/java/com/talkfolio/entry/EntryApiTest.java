package com.talkfolio.entry;

import com.talkfolio.support.IntegrationTest;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

import java.time.LocalDate;

import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** The owner API (/api/users/{username}/entries): create, read, update, delete and every rule around them. */
class EntryApiTest extends IntegrationTest {

    private static final String BASE = "/api/users/anmol/entries";

    @BeforeEach
    void setUp() {
        createOwner();
    }

    private ResultActions post(String json) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post(BASE)
                .header("Authorization", "Bearer " + API_KEY)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions put(long id, String json) throws Exception {
        return mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(BASE + "/" + id)
                .header("Authorization", "Bearer " + API_KEY)
                .contentType(MediaType.APPLICATION_JSON).content(json));
    }

    private ResultActions getPath(String path) throws Exception {
        return mvc.perform(get(path).header("Authorization", "Bearer " + API_KEY));
    }

    private long createdId(String json) throws Exception {
        String body = post(json).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
        return Long.parseLong(body.replaceAll(".*\"id\":(\\d+).*", "$1"));
    }

    @Nested
    class Create {

        @Test
        void createsAProjectWithAllFields() throws Exception {
            post("""
                    {"type":"PROJECT","title":"  TalkFolio  ","description":"Portfolio via Claude",
                     "link":"https://github.com/Anmolkp05/TalkFolio","tags":["Java"," Spring ","java"],
                     "isPublic":true,"entryDate":"2026-12-01","extra":{"stars":5,"stack":["boot","pg"]}}""")
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.id").isNumber())
                    .andExpect(jsonPath("$.title").value("TalkFolio"))            // trimmed
                    .andExpect(jsonPath("$.tags", contains("java", "spring")))   // trimmed, lowercased, duplicates removed
                    .andExpect(jsonPath("$.isPublic").value(true))
                    .andExpect(jsonPath("$.entryDate").value("2026-12-01"))
                    .andExpect(jsonPath("$.status").doesNotExist())
                    .andExpect(jsonPath("$.extra.stars").value(5))
                    .andExpect(jsonPath("$.extra.stack", contains("boot", "pg")));
        }

        @Test
        void appliesSafeDefaults() throws Exception {
            post("{\"type\":\"LEARNING\",\"title\":\"Binary search\"}")
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.isPublic").value(false))   // private unless asked
                    .andExpect(jsonPath("$.entryDate").value(LocalDate.now().toString()))
                    .andExpect(jsonPath("$.tags", empty()))
                    .andExpect(jsonPath("$.extra").isMap());
        }

        @Test
        void taskGetsTodoStatusByDefault() throws Exception {
            post("{\"type\":\"TASK\",\"title\":\"Revise graphs\"}")
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.status").value("TODO"));
        }

        @Test
        void statusIsRejectedForNonTasks() throws Exception {
            post("{\"type\":\"PROJECT\",\"title\":\"X\",\"status\":\"DONE\"}")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(containsString("only allowed for TASK")));
        }

        @Test
        void extraMayContainJsonNulls() throws Exception {
            // Used to crash with a 500 (Map.copyOf does not allow nulls).
            post("{\"type\":\"PROJECT\",\"title\":\"X\",\"extra\":{\"demo\":null,\"nested\":{\"a\":null}}}")
                    .andExpect(status().isCreated())
                    .andExpect(jsonPath("$.extra", hasKey("demo")));
        }
    }

    @Nested
    class Validation {

        @ParameterizedTest(name = "rejects {0}")
        @ValueSource(strings = {
                "{\"title\":\"no type\"}",
                "{\"type\":\"PROJECT\"}",
                "{\"type\":\"PROJECT\",\"title\":\"   \"}",
                "{\"type\":\"PROJECT\",\"title\":\"x\",\"tags\":[\"\"]}",
                "{\"type\":\"PROJECT\",\"title\":\"x\",\"tags\":[null]}",
                "{\"type\":\"PROJECT\",\"title\":\"x\",\"link\":\"javascript:alert(1)\"}",
                "{\"type\":\"PROJECT\",\"title\":\"x\",\"link\":\"JAVASCRIPT:alert(1)\"}",
                "{\"type\":\"PROJECT\",\"title\":\"x\",\"link\":\"data:text/html,<script>\"}",
                "{\"type\":\"PROJECT\",\"title\":\"x\",\"link\":\"github.com/no-scheme\"}",
                "{\"type\":\"PROJECT\",\"title\":\"x\",\"link\":\"https://has space.com\"}",
        })
        void rejectsInvalidInput(String json) throws Exception {
            post(json).andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.status").value(400))
                    .andExpect(jsonPath("$.detail").isNotEmpty());
        }

        @Test
        void titleLimitIs200Characters() throws Exception {
            post("{\"type\":\"PROJECT\",\"title\":\"" + "a".repeat(200) + "\"}").andExpect(status().isCreated());
            post("{\"type\":\"PROJECT\",\"title\":\"" + "a".repeat(201) + "\"}")
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.detail").value(containsString("title")));
        }

        @Test
        void atMost20Tags() throws Exception {
            String tags = String.join(",", java.util.stream.IntStream.range(0, 21).mapToObj(i -> "\"t" + i + "\"").toList());
            post("{\"type\":\"PROJECT\",\"title\":\"x\",\"tags\":[" + tags + "]}").andExpect(status().isBadRequest());
        }

        @Test
        void tagLongerThan40IsRejected() throws Exception {
            post("{\"type\":\"PROJECT\",\"title\":\"x\",\"tags\":[\"" + "t".repeat(41) + "\"]}").andExpect(status().isBadRequest());
        }

        @Test
        void unknownTypeIsA400NotA500() throws Exception {
            post("{\"type\":\"HOBBY\",\"title\":\"x\"}").andExpect(status().isBadRequest());
        }

        @Test
        void malformedJsonIsA400() throws Exception {
            post("{\"type\":\"PROJECT\",").andExpect(status().isBadRequest());
        }

        @Test
        void badDateIsA400() throws Exception {
            post("{\"type\":\"PROJECT\",\"title\":\"x\",\"entryDate\":\"19-12-2026\"}").andExpect(status().isBadRequest());
        }

        @Test
        void wrongTypeFilterIsA400() throws Exception {
            getPath(BASE + "?type=NOPE").andExpect(status().isBadRequest());
        }

        @Test
        void nonNumericIdIsA400() throws Exception {
            getPath(BASE + "/abc").andExpect(status().isBadRequest());
        }

        @Test
        void errorsNeverLeakStackTracesOrSql() throws Exception {
            post("{\"type\":\"PROJECT\",").andExpect(status().isBadRequest())
                    .andExpect(content().string(not(containsString("Exception"))))
                    .andExpect(content().string(not(containsString("at com."))));
        }
    }

    @Nested
    class ReadUpdateDelete {

        @Test
        void listsNewestFirstAndFiltersByType() throws Exception {
            createdId("{\"type\":\"PROJECT\",\"title\":\"old\",\"entryDate\":\"2025-01-01\"}");
            createdId("{\"type\":\"PROJECT\",\"title\":\"new\",\"entryDate\":\"2026-06-01\"}");
            createdId("{\"type\":\"TASK\",\"title\":\"task\",\"entryDate\":\"2026-01-01\"}");

            getPath(BASE).andExpect(status().isOk())
                    .andExpect(jsonPath("$[*].title", contains("new", "task", "old")));
            getPath(BASE + "?type=PROJECT").andExpect(jsonPath("$[*].title", contains("new", "old")));
        }

        @Test
        void sameDateIsOrderedByNewestId() throws Exception {
            createdId("{\"type\":\"LEARNING\",\"title\":\"first\",\"entryDate\":\"2026-01-01\"}");
            createdId("{\"type\":\"LEARNING\",\"title\":\"second\",\"entryDate\":\"2026-01-01\"}");
            getPath(BASE).andExpect(jsonPath("$[*].title", contains("second", "first")));
        }

        @Test
        void getsOneEntry() throws Exception {
            long id = createdId("{\"type\":\"PROJECT\",\"title\":\"one\"}");
            getPath(BASE + "/" + id).andExpect(status().isOk()).andExpect(jsonPath("$.title").value("one"));
        }

        @Test
        void missingEntryIs404() throws Exception {
            getPath(BASE + "/9999").andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.detail").value("Entry 9999 not found"));
        }

        @Test
        void unknownUserIs404() throws Exception {
            getPath("/api/users/nobody/entries").andExpect(status().isNotFound());
        }

        @Test
        void updateReplacesTheEntry() throws Exception {
            long id = createdId("{\"type\":\"PROJECT\",\"title\":\"v1\",\"tags\":[\"a\"],\"isPublic\":true}");
            put(id, "{\"type\":\"PROJECT\",\"title\":\"v2\",\"tags\":[\"b\"]}")
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.title").value("v2"))
                    .andExpect(jsonPath("$.tags", contains("b")))
                    .andExpect(jsonPath("$.isPublic").value(false));
        }

        @Test
        void updateCanTurnAProjectIntoATask() throws Exception {
            long id = createdId("{\"type\":\"PROJECT\",\"title\":\"x\"}");
            put(id, "{\"type\":\"TASK\",\"title\":\"x\"}").andExpect(jsonPath("$.status").value("TODO"));
        }

        @Test
        void updateValidatesToo() throws Exception {
            long id = createdId("{\"type\":\"PROJECT\",\"title\":\"x\"}");
            put(id, "{\"type\":\"PROJECT\",\"title\":\"\"}").andExpect(status().isBadRequest());
        }

        @Test
        void updateOfMissingEntryIs404() throws Exception {
            put(424242, "{\"type\":\"PROJECT\",\"title\":\"x\"}").andExpect(status().isNotFound());
        }

        @Test
        void deleteRemovesTheEntry() throws Exception {
            long id = createdId("{\"type\":\"PROJECT\",\"title\":\"bye\"}");
            mvc.perform(delete(BASE + "/" + id).header("Authorization", "Bearer " + API_KEY))
                    .andExpect(status().isNoContent());
            getPath(BASE + "/" + id).andExpect(status().isNotFound());
            mvc.perform(delete(BASE + "/" + id).header("Authorization", "Bearer " + API_KEY))
                    .andExpect(status().isNotFound());
        }
    }

    @Nested
    class OwnershipIsolation {

        @Test
        void oneUserCanNeverSeeOrTouchAnotherUsersEntry() throws Exception {
            createUser("ravi");
            String raviEntry = mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                            .post("/api/users/ravi/entries").header("Authorization", "Bearer " + API_KEY)
                            .contentType(MediaType.APPLICATION_JSON).content("{\"type\":\"TASK\",\"title\":\"ravi's secret\"}"))
                    .andReturn().getResponse().getContentAsString();
            long id = Long.parseLong(raviEntry.replaceAll(".*\"id\":(\\d+).*", "$1"));

            // Asking for Ravi's entry id under Anmol's URL must look exactly like "not found".
            getPath(BASE + "/" + id).andExpect(status().isNotFound());
            put(id, "{\"type\":\"TASK\",\"title\":\"hacked\"}").andExpect(status().isNotFound());
            mvc.perform(delete(BASE + "/" + id).header("Authorization", "Bearer " + API_KEY)).andExpect(status().isNotFound());
            getPath(BASE).andExpect(jsonPath("$", empty()));

            getPath("/api/users/ravi/entries/" + id).andExpect(jsonPath("$.title").value("ravi's secret"));
        }
    }
}
