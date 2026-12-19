package com.talkfolio.entry;

import com.talkfolio.user.User;
import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** One item in a user's log: a project, achievement, learning note or task. */
@Entity
@Table(name = "entries")
public class Entry {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    // Many entries belong to one user. LAZY = don't load the user unless we ask for it.
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "user_id")
    private User user;

    @Enumerated(EnumType.STRING)   // store "PROJECT", not 0, so the DB stays readable
    @Column(nullable = false, length = 20)
    private EntryType type;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(columnDefinition = "text")
    private String description;

    @Column(length = 500)
    private String link;

    // Maps to a Postgres TEXT[] column
    @JdbcTypeCode(SqlTypes.ARRAY)
    @Column(columnDefinition = "text[]", nullable = false)
    private List<String> tags = new ArrayList<>();

    @Enumerated(EnumType.STRING)
    @Column(length = 20)
    private TaskStatus status;

    @Column(name = "is_public", nullable = false)
    private boolean isPublic;

    @Column(name = "entry_date", nullable = false)
    private LocalDate entryDate = LocalDate.now();

    // Maps to a Postgres JSONB column: free-form extra fields per profession
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", nullable = false)
    private Map<String, Object> extra = new HashMap<>();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected Entry() {}

    public Entry(User user, EntryType type) {
        this.user = user;
        this.type = type;
    }

    @PreUpdate
    void touch() {
        this.updatedAt = Instant.now();
    }

    public Long getId() { return id; }
    public User getUser() { return user; }
    public EntryType getType() { return type; }
    public String getTitle() { return title; }
    public String getDescription() { return description; }
    public String getLink() { return link; }
    public List<String> getTags() { return tags; }
    public TaskStatus getStatus() { return status; }
    public boolean isPublic() { return isPublic; }
    public LocalDate getEntryDate() { return entryDate; }
    public Map<String, Object> getExtra() { return extra; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }

    public void setType(EntryType type) { this.type = type; }
    public void setTitle(String title) { this.title = title; }
    public void setDescription(String description) { this.description = description; }
    public void setLink(String link) { this.link = link; }
    public void setTags(List<String> tags) { this.tags = tags == null ? new ArrayList<>() : new ArrayList<>(tags); }
    public void setStatus(TaskStatus status) { this.status = status; }
    public void setPublic(boolean isPublic) { this.isPublic = isPublic; }
    public void setEntryDate(LocalDate entryDate) { this.entryDate = entryDate == null ? LocalDate.now() : entryDate; }
    public void setExtra(Map<String, Object> extra) { this.extra = extra == null ? new HashMap<>() : new HashMap<>(extra); }
}
