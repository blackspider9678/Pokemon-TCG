package com.spider.pokemon_tcg_addon.fabric;

import com.spider.pokemon_tcg_addon.item.PokemonItems;
import net.fabricmc.fabric.api.loot.v3.LootTableEvents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.storage.loot.LootPool;
import net.minecraft.world.level.storage.loot.entries.LootItem;
import net.minecraft.world.level.storage.loot.predicates.LootItemRandomChanceCondition;

public final class PokemonLootInject {
    private static final float PACK_CHANCE = 0.025f;

    public static void init() {
        LootTableEvents.MODIFY.register((key, tableBuilder, source, registries) -> {
            Identifier id = key.identifier();

            if (!"minecraft".equals(id.getNamespace())) return;
            if (!id.getPath().startsWith("chests/")) return;

            tableBuilder.withPool(
                    LootPool.lootPool()
                            .when(LootItemRandomChanceCondition.randomChance(PACK_CHANCE))
                            .add(LootItem.lootTableItem(PokemonItems.POKEMON_PACK))
            );
        });
    }

    private PokemonLootInject() {
    }
}
