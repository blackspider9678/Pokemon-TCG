package com.spider.pokemon_tcg_addon.fabric;

import com.spider.mtgcard.api.CardItemRegistry;
import com.spider.mtgcard.api.CardBackTextureRegistry;
import com.spider.pokemon_tcg_addon.Pokemon_tcg_addon;
import com.spider.pokemon_tcg_addon.item.PokemonItemGroup;
import com.spider.pokemon_tcg_addon.item.PokemonItems;
import com.spider.pokemon_tcg_addon.recipe.PokemonRecipes;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

public final class PokemonFabricRegistries {
    private static boolean registered;

    public static void register() {
        if (registered) return;
        registered = true;

        PokemonItems.initialize();
        Registry.register(BuiltInRegistries.ITEM, PokemonItems.POKEMON_CARD_ID, PokemonItems.POKEMON_CARD);
        Registry.register(BuiltInRegistries.ITEM, PokemonItems.POKEMON_PACK_ID, PokemonItems.POKEMON_PACK);
        CardItemRegistry.register(Pokemon_tcg_addon.GAME_ID, PokemonItems.POKEMON_CARD);
        CardBackTextureRegistry.registerItem(PokemonItems.POKEMON_CARD,
                Identifier.fromNamespaceAndPath(Pokemon_tcg_addon.MOD_ID, "textures/item/pokemon_card.png"));

        PokemonRecipes.register();
        Registry.register(BuiltInRegistries.RECIPE_SERIALIZER, PokemonRecipes.POKEMON_PACK_ID, PokemonRecipes.POKEMON_PACK);

        PokemonItemGroup.register();
        Registry.register(BuiltInRegistries.CREATIVE_MODE_TAB, id("main"), PokemonItemGroup.GROUP);
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Pokemon_tcg_addon.MOD_ID, path);
    }

    private PokemonFabricRegistries() {
    }
}
