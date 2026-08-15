package com.spider.pokemon_tcg_addon.item;

import com.spider.pokemon_tcg_addon.Pokemon_tcg_addon;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Item;

import java.util.function.Function;

public final class PokemonItems {
    public static final Item POKEMON_CARD = register("pokemon_card", PokemonCardItem::new, new Item.Properties());
    public static final Item POKEMON_PACK = register("pokemon_pack", PokemonPackItem::new, new Item.Properties());

    public static Item register(String path, Function<Item.Properties, Item> itemFactory, Item.Properties settings) {
        Identifier id = Identifier.fromNamespaceAndPath(Pokemon_tcg_addon.MOD_ID, path);
        ResourceKey<Item> key = ResourceKey.create(Registries.ITEM, id);
        Item item = itemFactory.apply(settings.setId(key));
        return Registry.register(BuiltInRegistries.ITEM, key, item);
    }

    public static void initialize() {
    }

    private PokemonItems() {
    }
}
