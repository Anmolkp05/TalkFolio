package com.talkfolio.user;

import com.talkfolio.user.UserDtos.CreateUserRequest;
import com.talkfolio.user.UserDtos.UserResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;

    public UserController(UserService userService) {
        this.userService = userService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public UserResponse create(@Valid @RequestBody CreateUserRequest req) {
        return UserResponse.from(userService.create(req));
    }

    @GetMapping("/{username}")
    public UserResponse get(@PathVariable String username) {
        return UserResponse.from(userService.getByUsername(username));
    }
}
