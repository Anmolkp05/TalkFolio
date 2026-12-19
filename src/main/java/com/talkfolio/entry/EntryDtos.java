package com.talkfolio.entry;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.Instant;
import java.time.LocalDate;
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
            @Size(max = 500) String link,
            List<@NotBlank @Size(max = 40) String> tags,
            TaskStatus status,
            Boolean isPublic,
            LocalDate entryDate,
            Map<String, Object> extra) {}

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
                    e.getEntryDate(), Map.copyOf(e.getExtra()), e.getCreatedAt(), e.getUpdatedAt());
        }
    }
}
