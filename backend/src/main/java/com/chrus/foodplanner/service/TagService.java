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

import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TagService {
    private final TagRepository tagRepository;

    @Transactional
    public TagResponse create(TagRequest request) {
        String normalizedName = request.getName().trim().toLowerCase();

        if (tagRepository.existsByNameIgnoreCase(normalizedName)) {
            throw new IllegalArgumentException("Tag with this name already exists");
        }

        Tag tag = new Tag();
        tag.setName(normalizedName);
        Tag savedTag = tagRepository.save(tag);

        return new TagResponse(savedTag.getId(), savedTag.getName());
    }

    @Transactional(readOnly = true)
    public List<TagResponse> findAllByOrderByNameAsc() {
        return tagRepository.findAllByOrderByNameAsc()
                .stream()
                .map(tag -> new TagResponse(tag.getId(), tag.getName()))
                .collect(Collectors.toList());
    }

    @Transactional
    public TagResponse update(User currentUser, UUID id, TagRequest request) {
        if (currentUser.getRole() != RoleEnum.ADMIN) {
            throw new AccessDeniedException("Only administrators can update this tag");
        }

        Tag tag = tagRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Tag not found"));

        String normalizedName = request.getName().trim().toLowerCase();

        if (!tag.getName().equals(normalizedName)) {
            if (tagRepository.existsByNameIgnoreCase(normalizedName)) {
                throw new IllegalArgumentException("Tag with this name already exists.");
            }
            tag.setName(normalizedName);
            tag = tagRepository.save(tag);
        }

        return new TagResponse(tag.getId(), tag.getName());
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
}