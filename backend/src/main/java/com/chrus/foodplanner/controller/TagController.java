package com.chrus.foodplanner.controller;

import com.chrus.foodplanner.dto.TagRequest;
import com.chrus.foodplanner.dto.TagResponse;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.service.TagService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

/**
 * REST controller for managing the tags that categorize meals.
 * Tags are shared by all users, and every authenticated user can browse them and add new ones.
 * Only administrators can edit and delete tags.
 */
@RestController
@RequestMapping("/api/tags")
@RequiredArgsConstructor
public class TagController {

    /** Service that handles the tag logic. */
    private final TagService tagService;

    /**
     * Creates a new tag. Its name cannot repeat the Polish or English name of an existing tag.
     *
     * @param request the validated DTO with the tag names
     * @return HTTP 200 OK containing the created {@link TagResponse}
     */
    @PostMapping
    public ResponseEntity<TagResponse> create(@Valid @RequestBody TagRequest request) {
        return ResponseEntity.ok(tagService.create(request));
    }

    /**
     * Retrieves all tags sorted by name.
     *
     * @return HTTP 200 OK with a list of {@link TagResponse} objects
     */
    @GetMapping
    public ResponseEntity<List<TagResponse>> getAllTags() {
        return ResponseEntity.ok(tagService.findAllByOrderByNameAsc());
    }

    /**
     * Updates the names of a tag. Available to administrators only.
     *
     * @param currentUser the currently authenticated administrator
     * @param id          the unique identifier of the tag to update
     * @param request     the validated DTO with the new tag names
     * @return HTTP 200 OK containing the updated {@link TagResponse}
     */
    @PutMapping("/{id}")
    public ResponseEntity<TagResponse> update(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id,
            @Valid @RequestBody TagRequest request) {

        return ResponseEntity.ok(tagService.update(currentUser, id, request));
    }

    /**
     * Deletes a tag. Available to administrators only.
     *
     * @param currentUser the currently authenticated administrator
     * @param id          the unique identifier of the tag to delete
     * @return HTTP 204 No Content upon successful deletion
     */
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal User currentUser,
            @PathVariable UUID id) {

        tagService.delete(currentUser, id);
        return ResponseEntity.noContent().build();
    }

}
