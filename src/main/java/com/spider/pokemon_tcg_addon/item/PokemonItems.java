package com.spider.pokemon_tcg_addon.item;

import com.spider.pokemon_tcg_addon.Pokemon_tcg_addon;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

import java.util.function.Function;

public final class PokemonItems {
    public static final Identifier POKEMON_CARD_ID = id("pokemon_card");
    public static final Identifier POKEMON_PACK_ID = id("pokemon_pack");

    public static final Item POKEMON_CARD = create(POKEMON_CARD_ID, PokemonCardItem::new, new Item.Properties());
    public static final Item POKEMON_PACK = create(POKEMON_PACK_ID, PokemonPackItem::new, new Item.Properties());

    public static void initialize() {
    }

    private static Item create(Identifier id, Function<Item.Properties, Item> itemFactory, Item.Properties settings) {
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
        return itemFactory.apply(settings.setId(key));
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(Pokemon_tcg_addon.MOD_ID, path);
    }

    private PokemonItems() {
    }
}
