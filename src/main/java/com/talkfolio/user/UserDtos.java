package com.talkfolio.user;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/** Request/response shapes for users. Records = short immutable data classes. */
public final class UserDtos {

    private UserDtos() {}

    public record CreateUserRequest(
            @NotBlank
            @Pattern(regexp = "^[a-z0-9_-]{3,40}$",
                     message = "3-40 chars: lowercase letters, digits, _ or -")
            String username,
            @NotBlank @Size(max = 100) String name,
            @Size(max = 200) String headline) {}

    public record UserResponse(Long id, String username, String name, String headline, Instant createdAt) {
        static UserResponse from(User u) {
            return new UserResponse(u.getId(), u.getUsername(), u.getName(), u.getHeadline(), u.getCreatedAt());
        }
    }
}
