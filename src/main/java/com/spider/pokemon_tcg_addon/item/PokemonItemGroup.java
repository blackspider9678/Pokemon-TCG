package com.spider.pokemon_tcg_addon.item;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;

public final class PokemonItemGroup {
    public static CreativeModeTab GROUP;

    public static void register() {
        if (GROUP != null) return;
        GROUP = CreativeModeTab.builder(CreativeModeTab.Row.TOP, 0)
                .icon(() -> new ItemStack(PokemonItems.POKEMON_PACK))
                .title(Component.translatable("itemGroup.pokemon_tcg_addon"))
                .displayItems((ctx, entries) -> {
                    entries.accept(new ItemStack(PokemonItems.POKEMON_PACK));
                    entries.accept(new ItemStack(PokemonItems.POKEMON_CARD));
                })
                .build();
    }

    private PokemonItemGroup() {
    }
}
