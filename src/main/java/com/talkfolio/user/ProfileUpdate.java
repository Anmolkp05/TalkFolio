package com.talkfolio.user;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * A PARTIAL profile change: every field is optional. null = "keep what is stored".
 * A list that is sent replaces the old list completely (send [] to clear it).
 * Used by both the REST API and Claude's update_profile tool.
 */
public record ProfileUpdate(
        @Size(min = 1, max = 100) String name,
        @Size(max = 200) String headline,
        @Size(max = 2000) String about,
        @Size(max = 100) String location,
        @Email @Size(max = 200) String email,
        @Size(max = 120) String availability,
        @Valid @Size(max = 10) List<Profile.Link> links,
        @Valid @Size(max = 10) List<Profile.Education> education,
        @Valid @Size(max = 15) List<Profile.SkillGroup> skills,
        @Valid @Size(max = 8) List<Profile.Highlight> highlights) {}
