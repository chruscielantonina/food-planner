package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.TagRequest;
import com.chrus.foodplanner.dto.TagResponse;
import com.chrus.foodplanner.exception.ResourceNotFoundException;
import com.chrus.foodplanner.model.Tag;
import com.chrus.foodplanner.model.User;
import com.chrus.foodplanner.model.enums.RoleEnum;
import com.chrus.foodplanner.repository.TagRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for {@link TagService}, verifying tag creation, normalization,
 * listing, and administrator-only update and deletion rules.
 */
@ExtendWith(MockitoExtension.class)
class TagServiceTest {

    @Mock
    private TagRepository tagRepository;

    @InjectMocks
    private TagService tagService;

    /**
     * Verifies that creating a tag trims and lowercases its name before persisting.
     */
    @Test
    void shouldCreateNormalizedTag() {
        TagRequest request = new TagRequest();
        request.setName("  Vegan  ");

        when(tagRepository.existsByAnyName(Set.of("vegan"))).thenReturn(false);
        when(tagRepository.save(any(Tag.class))).thenAnswer(invocation -> {
            Tag tag = invocation.getArgument(0);
            tag.setId(UUID.randomUUID());
            return tag;
        });

        TagResponse response = tagService.create(request);

        assertThat(response.getId()).isNotNull();
        assertThat(response.getName()).isEqualTo("vegan");
        verify(tagRepository).save(any(Tag.class));
    }

    /**
     * Verifies that the optional English name is normalized like the main name and blank values become null.
     */
    @Test
    void shouldStoreNormalizedEnglishName_whenCreatingTag() {
        TagRequest request = new TagRequest();
        request.setName("Wegańskie");
        request.setNameEn("  Vegan ");

        when(tagRepository.existsByAnyName(Set.of("wegańskie", "vegan"))).thenReturn(false);
        when(tagRepository.save(any(Tag.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TagResponse response = tagService.create(request);
        assertThat(response.getNameEn()).isEqualTo("vegan");

        TagRequest blankEn = new TagRequest();
        blankEn.setName("Obiad");
        blankEn.setNameEn("   ");
        when(tagRepository.existsByAnyName(Set.of("obiad"))).thenReturn(false);

        assertThat(tagService.create(blankEn).getNameEn()).isNull();
    }

    /**
     * Verifies that creating a duplicate tag throws {@link IllegalArgumentException}.
     */
    @Test
    void shouldThrowIllegalArgumentException_whenTagAlreadyExists() {
        TagRequest request = new TagRequest();
        request.setName("Vegan");

        when(tagRepository.existsByAnyName(Set.of("vegan"))).thenReturn(true);

        assertThatThrownBy(() -> tagService.create(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Tag with this name already exists");

        verify(tagRepository, never()).save(any());
    }

    /**
     * Verifies that a tag created with only an English name (English interface) stores that name
     * as the main name too, so it can always be displayed.
     */
    @Test
    void shouldUseEnglishNameAsMainName_whenPolishNameIsMissing() {
        TagRequest request = new TagRequest();
        request.setName("   ");
        request.setNameEn(" Gluten-Free ");

        when(tagRepository.existsByAnyName(Set.of("gluten-free"))).thenReturn(false);
        when(tagRepository.save(any(Tag.class))).thenAnswer(invocation -> invocation.getArgument(0));

        TagResponse response = tagService.create(request);

        assertThat(response.getName()).isEqualTo("gluten-free");
        assertThat(response.getNameEn()).isEqualTo("gluten-free");
    }

    /**
     * Verifies that a new tag cannot reuse another tag's English name as its name.
     */
    @Test
    void shouldThrowIllegalArgumentException_whenNameMatchesExistingEnglishName() {
        TagRequest request = new TagRequest();
        request.setNameEn("Breakfast");

        when(tagRepository.existsByAnyName(Set.of("breakfast"))).thenReturn(true);

        assertThatThrownBy(() -> tagService.create(request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Tag with this name already exists");

        verify(tagRepository, never()).save(any());
    }

    /**
     * Verifies that all tags are returned mapped to {@link TagResponse} in repository order.
     */
    @Test
    void shouldReturnAllTagsOrderedByName() {
        Tag breakfast = createTag("breakfast");
        Tag vegan = createTag("vegan");

        when(tagRepository.findAllByOrderByNameAsc()).thenReturn(List.of(breakfast, vegan));

        List<TagResponse> result = tagService.findAllByOrderByNameAsc();

        assertThat(result).hasSize(2);
        assertThat(result).extracting(TagResponse::getName).containsExactly("breakfast", "vegan");
    }

    /**
     * Verifies that an administrator can update a tag's name when the new name is available.
     */
    @Test
    void shouldUpdateTag_whenRequestedByAdmin() {
        User admin = createUser(RoleEnum.ADMIN);
        Tag existing = createTag("obiad");

        TagRequest request = new TagRequest();
        request.setName("  Lunch  ");

        when(tagRepository.findById(existing.getId())).thenReturn(Optional.of(existing));
        when(tagRepository.existsByAnyNameExcluding(Set.of("lunch"), existing.getId())).thenReturn(false);
        when(tagRepository.save(existing)).thenReturn(existing);

        TagResponse response = tagService.update(admin, existing.getId(), request);

        assertThat(response.getName()).isEqualTo("lunch");
        verify(tagRepository).save(existing);
    }

    /**
     * Verifies that a non-administrator receives {@link AccessDeniedException} when updating a tag.
     */
    @Test
    void shouldThrowAccessDeniedException_whenNonAdminUpdatesTag() {
        User regularUser = createUser(RoleEnum.USER);
        TagRequest request = new TagRequest();
        request.setName("lunch");

        assertThatThrownBy(() -> tagService.update(regularUser, UUID.randomUUID(), request))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Only administrators can update this tag");

        verifyNoInteractions(tagRepository);
    }

    /**
     * Verifies that updating a non-existent tag throws {@link ResourceNotFoundException}.
     */
    @Test
    void shouldThrowResourceNotFoundException_whenUpdatingMissingTag() {
        User admin = createUser(RoleEnum.ADMIN);
        UUID missingId = UUID.randomUUID();
        TagRequest request = new TagRequest();
        request.setName("lunch");

        when(tagRepository.findById(missingId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> tagService.update(admin, missingId, request))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Tag not found");
    }

    /**
     * Verifies that updating a tag to a name already used by another tag throws {@link IllegalArgumentException}.
     */
    @Test
    void shouldThrowIllegalArgumentException_whenUpdatingTagToExistingName() {
        User admin = createUser(RoleEnum.ADMIN);
        Tag existing = createTag("obiad");

        TagRequest request = new TagRequest();
        request.setName("vegan");

        when(tagRepository.findById(existing.getId())).thenReturn(Optional.of(existing));
        when(tagRepository.existsByAnyNameExcluding(Set.of("vegan"), existing.getId())).thenReturn(true);

        assertThatThrownBy(() -> tagService.update(admin, existing.getId(), request))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Tag with this name already exists.");

        verify(tagRepository, never()).save(any());
    }

    /**
     * Verifies that an administrator can delete an existing tag.
     */
    @Test
    void shouldDeleteTag_whenRequestedByAdmin() {
        User admin = createUser(RoleEnum.ADMIN);
        Tag existing = createTag("vegan");

        when(tagRepository.findById(existing.getId())).thenReturn(Optional.of(existing));

        tagService.delete(admin, existing.getId());

        verify(tagRepository).delete(existing);
    }

    /**
     * Verifies that a non-administrator receives {@link AccessDeniedException} when deleting a tag.
     */
    @Test
    void shouldThrowAccessDeniedException_whenNonAdminDeletesTag() {
        User regularUser = createUser(RoleEnum.USER);

        assertThatThrownBy(() -> tagService.delete(regularUser, UUID.randomUUID()))
                .isInstanceOf(AccessDeniedException.class)
                .hasMessage("Only administrators can delete tags");

        verifyNoInteractions(tagRepository);
    }

    /**
     * Verifies that deleting a non-existent tag throws {@link ResourceNotFoundException}.
     */
    @Test
    void shouldThrowResourceNotFoundException_whenDeletingMissingTag() {
        User admin = createUser(RoleEnum.ADMIN);
        UUID missingId = UUID.randomUUID();

        when(tagRepository.findById(missingId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> tagService.delete(admin, missingId))
                .isInstanceOf(ResourceNotFoundException.class)
                .hasMessage("Tag not found");

        verify(tagRepository, never()).delete(any());
    }

    private User createUser(RoleEnum role) {
        User user = new User();
        user.setId(UUID.randomUUID());
        user.setRole(role);
        return user;
    }

    private Tag createTag(String name) {
        Tag tag = new Tag();
        tag.setId(UUID.randomUUID());
        tag.setName(name);
        return tag;
    }
}