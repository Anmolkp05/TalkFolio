package com.talkfolio.user;

import jakarta.persistence.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

/** One person using TalkFolio. Maps to the "users" table. */
@Entity
@Table(name = "users")
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 40)
    private String username;

    @Column(nullable = false, length = 100)
    private String name;

    @Column(length = 200)
    private String headline;

    // The whole profile is one JSONB value; Hibernate converts it to/from the Profile record.
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "jsonb", nullable = false)
    private Profile profile = Profile.empty();

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected User() {
        // JPA needs an empty constructor
    }

    public User(String username, String name, String headline) {
        this.username = username;
        this.name = name;
        this.headline = headline;
    }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public String getName() { return name; }
    public String getHeadline() { return headline; }
    public Instant getCreatedAt() { return createdAt; }
    public Profile getProfile() { return profile == null ? Profile.empty() : profile; }

    public void setName(String name) { this.name = name; }
    public void setHeadline(String headline) { this.headline = headline; }
    public void setProfile(Profile profile) { this.profile = profile == null ? Profile.empty() : profile; }
}
