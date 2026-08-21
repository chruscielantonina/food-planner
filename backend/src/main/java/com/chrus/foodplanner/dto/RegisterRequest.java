package com.chrus.foodplanner.dto;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;

@Getter @Setter
public class RegisterRequest {

    private String firstName;
    private String lastName;
    private String email;
    private LocalDate dateOfBirth;
    private String password;
}
