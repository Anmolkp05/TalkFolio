package com.talkfolio.mcp;

import com.talkfolio.common.BadRequestException;
import com.talkfolio.entry.EntryDtos.EntryResponse;
import com.talkfolio.entry.EntryType;
import com.talkfolio.user.Profile;
import com.talkfolio.user.ProfileView;
import com.talkfolio.support.IntegrationTest;
import jakarta.validation.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** The profile tools, and the portfolio extras (links, highlights, featured) on project entries. */
@SuppressWarnings("unchecked")
class ProfileAndExtrasToolsTest extends IntegrationTest {

    @Autowired
    TalkfolioTools tools;

    @BeforeEach
    void setUp() {
        createOwner();
    }

    @Test
    void updateProfileThenGetProfile() {
        tools.updateProfile("Anmol Kamalapuri", "Java backend developer", "About me", "Assam, India",
                "me@example.com", "Open to internships",
                List.of(new Profile.Link("GitHub", "https://github.com/x")),
                List.of(new Profile.Education("Uni", "B.Tech", "2024 - 2028", "7.99/10", null)),
                List.of(new Profile.SkillGroup("Backend", List.of("Spring Boot"))),
                List.of(new Profile.Highlight("150+", "DSA problems")));

        ProfileView p = tools.getProfile();
        assertThat(p.name()).isEqualTo("Anmol Kamalapuri");
        assertThat(p.profile().skills()).extracting(Profile.SkillGroup::category).containsExactly("Backend");
        assertThat(p.profile().education().getFirst().score()).isEqualTo("7.99/10");
    }

    @Test
    void updateProfileOnlyChangesWhatIsSent() {
        tools.updateProfile(null, "Headline", "About", null, null, null, null, null,
                List.of(new Profile.SkillGroup("Backend", List.of("Java"))), null);
        tools.updateProfile(null, null, "Changed about", null, null, null, null, null, null, null);

        ProfileView p = tools.getProfile();
        assertThat(p.profile().about()).isEqualTo("Changed about");
        assertThat(p.headline()).isEqualTo("Headline");
        assertThat(p.profile().skills()).hasSize(1);
    }

    @Test
    void updateProfileIsValidated() {
        assertThatThrownBy(() -> tools.updateProfile(null, null, null, null, "bad-email", null, null, null, null, null))
                .isInstanceOf(ConstraintViolationException.class);
        assertThatThrownBy(() -> tools.updateProfile(null, null, null, null, null, null,
                List.of(new Profile.Link("x", "javascript:alert(1)")), null, null, null))
                .isInstanceOf(ConstraintViolationException.class);
    }

    @Test
    void projectExtrasAreStored() {
        EntryResponse e = tools.addEntry(EntryType.PROJECT, "UltraLab", null, "https://github.com/x/backend",
                List.of("spring-boot"), true, "2025-05-01", null,
                List.of(new Profile.Link("Live demo", "https://demo.example.com")),
                List.of("Built RBAC with Spring Security", "  "), true);

        assertThat(e.extra()).containsEntry("featured", true);
        assertThat((List<Object>) e.extra().get("highlights")).containsExactly("Built RBAC with Spring Security");
        assertThat((List<Object>) e.extra().get("links")).containsExactly(Map.of("label", "Live demo", "url", "https://demo.example.com"));
    }

    @Test
    void updateEntryKeepsExtrasUnlessReplaced() {
        EntryResponse e = tools.addEntry(EntryType.PROJECT, "P", null, null, null, true, null, null,
                null, List.of("point one"), true);
        EntryResponse u = tools.updateEntry(e.id(), "P2", null, null, null, null, null, null, null, null, false);

        assertThat((List<Object>) u.extra().get("highlights")).containsExactly("point one");
        assertThat(u.extra()).containsEntry("featured", false);
    }

    @Test
    void unsafeOrTooManyExtrasAreRejected() {
        assertThatThrownBy(() -> tools.addEntry(EntryType.PROJECT, "P", null, null, null, true, null, null,
                List.of(new Profile.Link("x", "javascript:alert(1)")), null, null))
                .isInstanceOf(ConstraintViolationException.class);
        List<Profile.Link> six = java.util.stream.IntStream.range(0, 6)
                .mapToObj(i -> new Profile.Link("l" + i, "https://x.com/" + i)).toList();
        assertThatThrownBy(() -> tools.addEntry(EntryType.PROJECT, "P", null, null, null, true, null, null, six, null, null))
                .isInstanceOf(BadRequestException.class);
        assertThatThrownBy(() -> tools.addEntry(EntryType.PROJECT, "P", null, null, null, true, null, null, null,
                List.of("x".repeat(301)), null))
                .isInstanceOf(BadRequestException.class);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM entries", Integer.class)).isZero();
    }
}
