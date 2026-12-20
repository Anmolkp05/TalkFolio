package com.talkfolio.user;

import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

/** Profile over REST: owners edit under /api/users (key needed), anyone reads under /api/public. */
@RestController
public class ProfileController {

    private final ProfileService profiles;

    public ProfileController(ProfileService profiles) {
        this.profiles = profiles;
    }

    @GetMapping("/api/public/{username}/profile")
    public ProfileView publicProfile(@PathVariable String username) {
        return profiles.get(username);
    }

    @GetMapping("/api/users/{username}/profile")
    public ProfileView get(@PathVariable String username) {
        return profiles.get(username);
    }

    @PatchMapping("/api/users/{username}/profile")
    public ProfileView update(@PathVariable String username, @Valid @RequestBody ProfileUpdate change) {
        return profiles.update(username, change);
    }
}
