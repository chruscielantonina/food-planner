package com.chrus.foodplanner.controller;

import com.chrus.foodplanner.model.User;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    @GetMapping("/me")
    public String me(@AuthenticationPrincipal User currentUser) {
        return "Logged in as: " + currentUser.getEmail() + " (id: " + currentUser.getId() + ")";
    }
}