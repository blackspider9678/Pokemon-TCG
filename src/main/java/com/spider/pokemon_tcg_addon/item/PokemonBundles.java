package com.spider.pokemon_tcg_addon.item;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public final class PokemonBundles {
    private static final Identifier YELLOW_BUNDLE_ID = Identifier.fromNamespaceAndPath("minecraft", "yellow_bundle");

    public static Item yellowBundleItem() {
        Item item = BuiltInRegistries.ITEM.getValue(YELLOW_BUNDLE_ID);
        return item == null || item == Items.AIR ? Items.BUNDLE : item;
    }

    public static ItemStack yellowBundleStack() {
        return new ItemStack(yellowBundleItem());
    }

    public static boolean isYellowBundle(ItemStack stack) {
        return stack != null && stack.is(yellowBundleItem());
    }

    private PokemonBundles() {
    }
}
