package com.talkfolio.user;

import com.talkfolio.common.BadRequestException;
import com.talkfolio.common.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class UserService {

    private final UserRepository users;

    public UserService(UserRepository users) {
        this.users = users;
    }

    @Transactional
    public User create(UserDtos.CreateUserRequest req) {
        if (users.existsByUsername(req.username())) {
            throw new BadRequestException("Username '" + req.username() + "' is already taken");
        }
        return users.save(new User(req.username(), req.name(), req.headline()));
    }

    @Transactional(readOnly = true)
    public User getByUsername(String username) {
        return users.findByUsername(username)
                .orElseThrow(() -> new NotFoundException("User '" + username + "' not found"));
    }
}
