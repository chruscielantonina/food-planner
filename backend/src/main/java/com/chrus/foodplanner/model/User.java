package com.chrus.foodplanner.model;

import java.sql.Timestamp;
import java.util.Date;
import java.util.UUID;

public class User {
    private UUID id;
    private String firstName;
    private String lastName;
    private String email;
    private Date dateOfBirth;
    private String passwordHash;
    private RoleEnum role;
    private Timestamp createdAt;
}
