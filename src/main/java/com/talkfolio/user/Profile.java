package com.talkfolio.user;

import com.fasterxml.jackson.annotation.JsonProperty;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Everything about a person that is not a dated event: the top part of a resume.
 * Stored as one JSONB value in users.profile. Entries (projects, achievements...) stay the timeline.
 *
 * Records are immutable: to change a profile we build a new one (see ProfileService.merge).
 */
public record Profile(
        @Size(max = 2000) String about,
        @Size(max = 100) String location,
        @Email @Size(max = 200) String email,
        @Size(max = 120) String availability,
        @Valid @Size(max = 10) List<Link> links,
        @Valid @Size(max = 10) List<Education> education,
        @Valid @Size(max = 15) List<SkillGroup> skills,
        @Valid @Size(max = 8) List<Highlight> highlights) {

    public static final String WEB_URL = "^https?://\\S+$";

    public static Profile empty() {
        return new Profile(null, null, null, null, List.of(), List.of(), List.of(), List.of());
    }

    /** Normalises nulls to empty lists, so templates and JSON never have to deal with null lists. */
    public Profile {
        links = links == null ? List.of() : List.copyOf(links);
        education = education == null ? List.of() : List.copyOf(education);
        skills = skills == null ? List.of() : List.copyOf(skills);
        highlights = highlights == null ? List.of() : List.copyOf(highlights);
    }

    /** A labelled web link, e.g. GitHub or LinkedIn. Only http(s), so no "javascript:" links. */
    public record Link(
            @NotBlank @Size(max = 40) String label,
            @NotBlank @Size(max = 500)
            @Pattern(regexp = WEB_URL, flags = Pattern.Flag.CASE_INSENSITIVE,
                     message = "must be a web address starting with http:// or https://")
            String url) {}

    /**
     * One school, college or university. Free-text periods/scores so it fits every country.
     * required = false tells the MCP JSON schema that Claude may leave these out.
     */
    public record Education(
            @NotBlank @Size(max = 150) String institution,
            @JsonProperty(required = false) @Size(max = 150) String degree,
            @JsonProperty(required = false) @Size(max = 60) String period,
            @JsonProperty(required = false) @Size(max = 60) String score,
            @JsonProperty(required = false) @Size(max = 300) String details) {}

    /** A group of skills, e.g. "Backend" -> [Spring Boot, PostgreSQL]. */
    public record SkillGroup(
            @NotBlank @Size(max = 40) String category,
            @Size(max = 30) List<@NotBlank @Size(max = 40) String> items) {
        public SkillGroup {
            items = items == null ? List.of() : List.copyOf(items);
        }
    }

    /** A headline number for the hero section, e.g. "150+" / "DSA problems solved". */
    public record Highlight(
            @NotBlank @Size(max = 20) String value,
            @NotBlank @Size(max = 60) String label) {}
}
