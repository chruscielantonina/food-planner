package com.chrus.foodplanner.service;

import com.chrus.foodplanner.dto.*;
import com.chrus.foodplanner.model.*;
import com.chrus.foodplanner.repository.IngredientRepository;
import com.chrus.foodplanner.repository.MealRepository;
import com.chrus.foodplanner.repository.TagRepository;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MealService {

    private final MealRepository mealRepository;
    private final IngredientRepository ingredientRepository;
    private final TagRepository tagRepository;

    /**
     * Retrieves all meals available to the current user (public meals + their own private meals).
     */
    public List<MealResponse> getAllMeals(User currentUser) {
        List<Meal> availableMeals = mealRepository.findAllAvailableForUser(currentUser);

        return availableMeals.stream()
                .map(this::mapToResponse)
                .collect(Collectors.toList());
    }

    /**
     * Creates a new private meal for the current user (UC-4.5).
     */
    @Transactional
    public MealResponse createMeal(MealRequest request, User currentUser) {
        Meal meal = new Meal();
        meal.setName(request.getName());
        meal.setUser(currentUser);
        meal.setPublic(false);
        meal.setCreatedAt(java.time.LocalDateTime.now());

        if (request.getParentMealId() != null) {
            meal.setParentMeal(mealRepository.getReferenceById(request.getParentMealId()));
        }

        if (request.getLeadingIngredientId() != null) {
            meal.setLeadingIngredient(ingredientRepository.getReferenceById(request.getLeadingIngredientId()));
        }

        if (request.getIngredients() != null) {
            List<MealIngredient> mealIngredients = request.getIngredients().stream()
                    .map(req -> {
                        MealIngredient mi = new MealIngredient();
                        mi.setMeal(meal);
                        mi.setIngredient(ingredientRepository.getReferenceById(req.getIngredientId()));
                        mi.setWeightG(req.getWeightG());
                        return mi;
                    }).collect(Collectors.toList());
            meal.setIngredients(mealIngredients);
        }

        if (request.getTagIds() != null) {
            List<MealTag> mealTags = request.getTagIds().stream()
                    .map(tagId -> {
                        MealTag mt = new MealTag();
                        mt.setMeal(meal);
                        mt.setTag(tagRepository.getReferenceById(tagId));
                        return mt;
                    }).collect(Collectors.toList());
            meal.setTags(mealTags);
        }

        Meal savedMeal = mealRepository.save(meal);
        return mapToResponse(savedMeal);
    }

    private MealResponse mapToResponse(Meal meal) {
        return MealResponse.builder()
                .id(meal.getId())
                .name(meal.getName())
                .parentMealId(meal.getParentMeal() != null ? meal.getParentMeal().getId() : null)
                .leadingIngredientId(meal.getLeadingIngredient() != null ? meal.getLeadingIngredient().getId() : null)
                .leadingIngredientName(meal.getLeadingIngredient() != null ? meal.getLeadingIngredient().getName() : null)
                .createdAt(meal.getCreatedAt())

                .ingredients(meal.getIngredients() != null ? meal.getIngredients().stream()
                        .map(mi -> new MealIngredientResponse(
                                mi.getId(),
                                IngredientResponse.builder()
                                        .id(mi.getIngredient().getId())
                                        .name(mi.getIngredient().getName())
                                        .build(),
                                mi.getWeightG()
                        )).collect(Collectors.toList()) : List.of())

                .tags(meal.getTags() != null ? meal.getTags().stream()
                        .map(mt -> new TagResponse(
                                mt.getTag().getId(),
                                mt.getTag().getName()
                        )).collect(Collectors.toList()) : List.of())
                .build();
    }
}
