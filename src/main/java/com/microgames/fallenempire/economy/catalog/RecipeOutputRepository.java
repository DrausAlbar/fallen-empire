package com.microgames.fallenempire.economy.catalog;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

public interface RecipeOutputRepository extends JpaRepository<RecipeOutput, Long> {

    List<RecipeOutput> findByRecipeId(Long recipeId);
}
