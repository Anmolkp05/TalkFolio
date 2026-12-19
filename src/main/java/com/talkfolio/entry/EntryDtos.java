package com.talkfolio.entry;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * DTOs = what goes in and out of the API. We never expose the JPA entity directly,
 * so the database shape and the API shape can change independently.
 */
public final class EntryDtos {

    private EntryDtos() {}

    public record EntryRequest(
            @NotNull EntryType type,
            @NotBlank @Size(max = 200) String title,
            @Size(max = 5000) String description,
            // Only real web links. Blocks "javascript:..." links, which would run code
            // in a visitor's browser when shown on the portfolio page (an XSS attack).
            @Size(max = 500)
            @Pattern(regexp = "^https?://\\S+$", flags = Pattern.Flag.CASE_INSENSITIVE,
                     message = "must be a web address starting with http:// or https://")
            String link,
            @Size(max = 20) List<@NotBlank @Size(max = 40) String> tags,
            TaskStatus status,
            Boolean isPublic,
            LocalDate entryDate,
            @Size(max = 50) Map<String, Object> extra) {}

    public record EntryResponse(
            Long id,
            EntryType type,
            String title,
            String description,
            String link,
            List<String> tags,
            TaskStatus status,
            boolean isPublic,
            LocalDate entryDate,
            Map<String, Object> extra,
            Instant createdAt,
            Instant updatedAt) {

        public static EntryResponse from(Entry e) {
            return new EntryResponse(e.getId(), e.getType(), e.getTitle(), e.getDescription(),
                    e.getLink(), List.copyOf(e.getTags()), e.getStatus(), e.isPublic(),
                    e.getEntryDate(), readOnlyCopy(e.getExtra()), e.getCreatedAt(), e.getUpdatedAt());
        }

        /**
         * Map.copyOf() would crash on JSON nulls like {"github": null}, so we copy
         * into a LinkedHashMap (allows nulls, keeps key order) and wrap it read-only.
         */
        private static Map<String, Object> readOnlyCopy(Map<String, Object> extra) {
            return extra == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(extra));
        }
    }
}
