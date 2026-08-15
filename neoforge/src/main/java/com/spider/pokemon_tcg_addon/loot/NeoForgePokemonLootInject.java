package com.spider.pokemon_tcg_addon.loot;

import com.spider.pokemon_tcg_addon.item.PokemonItems;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;
import net.neoforged.neoforge.event.LootTableLoadEvent;

public final class NeoForgePokemonLootInject {
    private static final float PACK_CHANCE = 0.025f;

    public static void onLootTableLoad(LootTableLoadEvent event) {
        Identifier id = event.getName();

        if (!"minecraft".equals(id.getNamespace())) return;
        if (!id.getPath().startsWith("chests/")) return;

        event.getTable().addPool(
                LootPool.lootPool()
                        .when(LootItemRandomChanceCondition.randomChance(PACK_CHANCE))
                        .add(LootItem.lootTableItem(PokemonItems.POKEMON_PACK))
                        .build()
        );
    }

    private NeoForgePokemonLootInject() {
    }
}
