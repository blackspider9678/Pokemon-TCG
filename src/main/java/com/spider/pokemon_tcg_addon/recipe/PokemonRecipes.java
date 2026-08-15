package com.spider.pokemon_tcg_addon.recipe;

import com.spider.pokemon_tcg_addon.Pokemon_tcg_addon;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.crafting.RecipeSerializer;

public final class PokemonRecipes {
    public static final Identifier POKEMON_PACK_ID =
            Identifier.fromNamespaceAndPath(Pokemon_tcg_addon.MOD_ID, "pokemon_pack");
    public static final RecipeSerializer<PokemonPackRecipe> POKEMON_PACK =
            new RecipeSerializer<>(PokemonPackRecipe.CODEC, PokemonPackRecipe.STREAM_CODEC);

    public static void register() {
    }

    private PokemonRecipes() {
    }
}
