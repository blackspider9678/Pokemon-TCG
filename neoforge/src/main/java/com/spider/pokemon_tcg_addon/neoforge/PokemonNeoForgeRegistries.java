package com.spider.pokemon_tcg_addon.neoforge;

import com.spider.mtgcard.api.CardItemRegistry;
import com.spider.mtgcard.api.CardBackTextureRegistry;
import com.spider.pokemon_tcg_addon.Pokemon_tcg_addon;
import com.spider.pokemon_tcg_addon.item.PokemonItemGroup;
import com.spider.pokemon_tcg_addon.item.PokemonItems;
import com.spider.pokemon_tcg_addon.recipe.PokemonRecipes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.RegisterEvent;

public final class PokemonNeoForgeRegistries {
    public static void register(IEventBus modBus) {
        modBus.addListener(PokemonNeoForgeRegistries::registerEntries);
    }

    private static void registerEntries(RegisterEvent event) {
        if (event.getRegistryKey().equals(Registries.ITEM)) {
            PokemonItems.initialize();
            event.register(Registries.ITEM, PokemonItems.POKEMON_CARD_ID, () -> PokemonItems.POKEMON_CARD);
            event.register(Registries.ITEM, PokemonItems.POKEMON_PACK_ID, () -> PokemonItems.POKEMON_PACK);
            CardItemRegistry.register(Pokemon_tcg_addon.GAME_ID, PokemonItems.POKEMON_CARD);
            CardBackTextureRegistry.registerItem(PokemonItems.POKEMON_CARD,
                    Identifier.fromNamespaceAndPath(Pokemon_tcg_addon.MOD_ID, "textures/item/pokemon_card.png"));
            return;
        }

        if (event.getRegistryKey().equals(Registries.RECIPE_SERIALIZER)) {
            PokemonRecipes.register();
            event.register(Registries.RECIPE_SERIALIZER, PokemonRecipes.POKEMON_PACK_ID, () -> PokemonRecipes.POKEMON_PACK);
            return;
        }

        if (event.getRegistryKey().equals(Registries.CREATIVE_MODE_TAB)) {
            PokemonItemGroup.register();
            event.register(Registries.CREATIVE_MODE_TAB, id("main"), () -> PokemonItemGroup.GROUP);
        }
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Pokemon_tcg_addon.MOD_ID, path);
    }

    private PokemonNeoForgeRegistries() {
    }
}
