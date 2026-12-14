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

@Service
@RequiredArgsConstructor
public class TagService {
    private final TagRepository tagRepository;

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

    @Transactional(readOnly = true)
    public List<TagResponse> findAllByOrderByNameAsc() {
        return tagRepository.findAllByOrderByNameAsc()
                .stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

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