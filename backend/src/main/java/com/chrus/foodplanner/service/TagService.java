package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.TagResponse;
import com.chrus.foodplanner.repository.TagRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TagService {
    private final TagRepository tagRepository;

    public List<TagResponse>  findAllByOrderByNameAsc() {
        return tagRepository.findAllByOrderByNameAsc()
                .stream()
                .map(tag -> new TagResponse(tag.getId(), tag.getName()))
                .collect(Collectors.toList());
    }
}
