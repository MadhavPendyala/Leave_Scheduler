package com.example.leavescheduler.security;

import com.example.leavescheduler.model.User;
import com.example.leavescheduler.repository.UserRepository;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/** Looks up the logged-in user's entity. */
@Component
public class CurrentUser {

    private final UserRepository users;

    public CurrentUser(UserRepository users) {
        this.users = users;
    }

    public User get() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return users.findByEmailIgnoreCase(auth.getName())
                .orElseThrow(() -> new IllegalStateException("Logged-in user not found"));
    }
}
