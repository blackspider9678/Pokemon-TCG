package com.spider.pokemon_tcg_addon.item;

import com.spider.pokemon_tcg_addon.Pokemon_tcg_addon;
import net.fabricmc.fabric.api.creativetab.v1.FabricCreativeModeTab;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

public final class PokemonItemGroup {
    public static CreativeModeTab GROUP;

    public static void register() {
        GROUP = Registry.register(
                BuiltInRegistries.CREATIVE_MODE_TAB,
                Identifier.fromNamespaceAndPath(Pokemon_tcg_addon.MOD_ID, "main"),
                FabricCreativeModeTab.builder()
                        .icon(() -> new ItemStack(PokemonItems.POKEMON_PACK))
                        .title(Component.translatable("itemGroup.pokemon_tcg_addon"))
                        .displayItems((ctx, entries) -> {
                            entries.accept(new ItemStack(PokemonItems.POKEMON_PACK));
                            entries.accept(new ItemStack(PokemonItems.POKEMON_CARD));
                        })
                        .build()
        );
    }

    private PokemonItemGroup() {
    }
}
