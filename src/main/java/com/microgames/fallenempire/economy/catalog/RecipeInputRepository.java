package com.microgames.fallenempire.economy.catalog;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RecipeInputRepository extends JpaRepository<RecipeInput, Long> {

    List<RecipeInput> findByRecipeId(Long recipeId);
}
