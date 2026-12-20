package com.talkfolio.user;

import jakarta.validation.Valid;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.annotation.Validated;

/** Reads and updates a user's profile. Validated here so REST and Claude get identical checks. */
@Service
@Validated
public class ProfileService {

    private final UserService users;

    public ProfileService(UserService users) {
        this.users = users;
    }

    @Transactional(readOnly = true)
    public ProfileView get(String username) {
        return ProfileView.from(users.getByUsername(username));
    }

    @Transactional
    public ProfileView update(String username, @Valid ProfileUpdate change) {
        User user = users.getByUsername(username);
        if (change.name() != null) {
            user.setName(change.name().strip());
        }
        if (change.headline() != null) {
            user.setHeadline(blankToNull(change.headline()));
        }
        user.setProfile(merge(user.getProfile(), change));
        return ProfileView.from(user); // saved automatically when the transaction commits
    }

    /** Builds a new Profile: fields that were sent win, the rest keep their stored value. */
    static Profile merge(Profile current, ProfileUpdate c) {
        return new Profile(
                c.about() != null ? blankToNull(c.about()) : current.about(),
                c.location() != null ? blankToNull(c.location()) : current.location(),
                c.email() != null ? blankToNull(c.email()) : current.email(),
                c.availability() != null ? blankToNull(c.availability()) : current.availability(),
                c.links() != null ? c.links() : current.links(),
                c.education() != null ? c.education() : current.education(),
                c.skills() != null ? c.skills() : current.skills(),
                c.highlights() != null ? c.highlights() : current.highlights());
    }

    /** Sending "" clears a text field. */
    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s.strip();
    }
}
