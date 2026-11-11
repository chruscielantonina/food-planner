package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.TagRequest;
import com.chrus.foodplanner.dto.TagResponse;
import com.chrus.foodplanner.model.Tag;
import com.chrus.foodplanner.repository.TagRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TagService {
    private final TagRepository tagRepository;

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

    public List<TagResponse>  findAllByOrderByNameAsc() {
        return tagRepository.findAllByOrderByNameAsc()
                .stream()
                .map(tag -> new TagResponse(tag.getId(), tag.getName()))
                .collect(Collectors.toList());
    }
}
