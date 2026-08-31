package com.chrus.foodplanner.controller;

import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping("/me")
    public String me(@AuthenticationPrincipal User currentUser) {
        return "Logged in as: " + currentUser.getEmail() + " (id: " + currentUser.getId() + ")";
    }

    @DeleteMapping("/me")
    public ResponseEntity<Void> deleteMe(@AuthenticationPrincipal User currentUser) {
        userService.deleteCurrentUser(currentUser);
        return ResponseEntity.noContent().build();
    }
}