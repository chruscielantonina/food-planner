package com.chrus.foodplanner.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.UUID;

@Data
@AllArgsConstructor
public class TagResponse {
    private UUID id;
    private String name;
    private String nameEn;
}