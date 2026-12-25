package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.TagRequest;
import com.chrus.foodplanner.dto.TagResponse;
import com.chrus.foodplanner.exception.ResourceNotFoundException;
import com.chrus.foodplanner.model.Tag;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.model.enums.RoleEnum;
import com.chrus.foodplanner.repository.TagRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Service responsible for managing the tags used to categorize meals and define dietary exclusions.
 * Tags are shared by all users: anyone can add one, but only administrators can edit or delete them.
 * Names are stored in lowercase and must be unique across both the Polish and English versions.
 */
@Service
@RequiredArgsConstructor
public class TagService {

    /** Provides access to the tags stored in the database. */
    private final TagRepository tagRepository;

    /**
     * Creates a new tag after checking that none of its names is already used.
     *
     * @param request the Polish and/or English name of the tag
     * @return the created tag
     * @throws IllegalArgumentException if another tag already uses one of the names
     */
    @Transactional
    public TagResponse create(TagRequest request) {
        String normalizedName = request.resolveName().toLowerCase();
        String normalizedNameEn = normalizeNameEn(request.getNameEn());

        if (tagRepository.existsByAnyName(namesOf(normalizedName, normalizedNameEn))) {
            throw new IllegalArgumentException("Tag with this name already exists");
        }

        Tag tag = new Tag();
        tag.setName(normalizedName);
        tag.setNameEn(normalizedNameEn);
        Tag savedTag = tagRepository.save(tag);

        return mapToResponse(savedTag);
    }

    /**
     * Retrieves all tags sorted alphabetically by their main name.
     *
     * @return a sorted list of tags
     */
    @Transactional(readOnly = true)
    public List<TagResponse> findAllByOrderByNameAsc() {
        return tagRepository.findAllByOrderByNameAsc()
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /**
     * Changes the names of an existing tag. Only administrators can perform this action.
     *
     * @param currentUser the currently authenticated user
     * @param id          the unique identifier of the tag to update
     * @param request     the new names of the tag
     * @return the updated tag
     * @throws AccessDeniedException     if the user is not an administrator
     * @throws ResourceNotFoundException if the tag does not exist
     * @throws IllegalArgumentException  if another tag already uses one of the names
     */
    @Transactional
    public TagResponse update(User currentUser, UUID id, TagRequest request) {
        if (currentUser.getRole() != RoleEnum.ADMIN) {
            throw new AccessDeniedException("Only administrators can update this tag");
        }

        Tag tag = tagRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tag not found"));

        String normalizedName = request.resolveName().toLowerCase();
        String normalizedNameEn = normalizeNameEn(request.getNameEn());

        if (tagRepository.existsByAnyNameExcluding(namesOf(normalizedName, normalizedNameEn), tag.getId())) {
            throw new IllegalArgumentException("Tag with this name already exists.");
        }
        tag.setName(normalizedName);
        tag.setNameEn(normalizedNameEn);
        tag = tagRepository.save(tag);

        return mapToResponse(tag);
    }

    /**
     * Permanently deletes a tag. Only administrators can perform this action.
     *
     * @param currentUser the currently authenticated user
     * @param id          the unique identifier of the tag to delete
     * @throws AccessDeniedException     if the user is not an administrator
     * @throws ResourceNotFoundException if the tag does not exist
     */
    @Transactional
    public void delete(User currentUser, UUID id) {
        if (currentUser.getRole() != RoleEnum.ADMIN) {
            throw new AccessDeniedException("Only administrators can delete tags");
        }

        Tag tag = tagRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tag not found"));

        tagRepository.delete(tag);
    }

    /**
     * Collects the names a new or edited tag would use, so that neither of them repeats
     * an existing tag's Polish or English name.
     */
    private Set<String> namesOf(String name, String nameEn) {
        Set<String> names = new HashSet<>();
        names.add(name);
        if (nameEn != null) {
            names.add(nameEn);
        }
        return names;
    }

    /** Converts a {@link Tag} entity to its response DTO. */
    private TagResponse mapToResponse(Tag tag) {
        return new TagResponse(tag.getId(), tag.getName(), tag.getNameEn());
    }

    /**
     * Normalizes the optional English name the same way as the main name (trimmed, lowercase);
     * blank values are stored as null.
     */
    private String normalizeNameEn(String nameEn) {
        if (nameEn == null || nameEn.isBlank()) {
            return null;
        }
        return nameEn.trim().toLowerCase();
    }
}