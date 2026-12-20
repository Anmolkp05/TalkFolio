package com.talkfolio.user;

/** What the API returns for a profile: identity + the profile details. */
public record ProfileView(String username, String name, String headline, Profile profile) {

    public static ProfileView from(User u) {
        return new ProfileView(u.getUsername(), u.getName(), u.getHeadline(), u.getProfile());
    }
}
