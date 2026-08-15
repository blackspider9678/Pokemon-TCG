package com.spider.pokemon_tcg_addon.recipe;

import com.spider.pokemon_tcg_addon.Pokemon_tcg_addon;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;

public final class PokemonRecipes {
    public static final RecipeSerializer<PokemonPackRecipe> POKEMON_PACK = Registry.register(
            BuiltInRegistries.RECIPE_SERIALIZER,
            Identifier.fromNamespaceAndPath(Pokemon_tcg_addon.MOD_ID, "pokemon_pack"),
            new CustomRecipe.Serializer<>(PokemonPackRecipe::new)
    );

    public static void register() {
    }

    private PokemonRecipes() {
    }
}
