package com.spider.pokemon_tcg_addon.client.compat.jei;

import com.spider.pokemon_tcg_addon.Pokemon_tcg_addon;
import com.spider.pokemon_tcg_addon.item.PokemonBundles;
import com.spider.pokemon_tcg_addon.item.PokemonItems;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.display.SlotDisplay;

import java.util.List;

@JeiPlugin
public final class PokemonJeiPlugin implements IModPlugin {
    private static final Identifier PLUGIN_ID = Identifier.fromNamespaceAndPath(Pokemon_tcg_addon.MOD_ID, "jei_plugin");

    @Override
    public Identifier getPluginUid() {
        return PLUGIN_ID;
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        CraftingRecipe recipe = registration.getVanillaRecipeFactory()
                .createShapedRecipeBuilder(
                        CraftingBookCategory.MISC,
                        new SlotDisplay.ItemSlotDisplay(PokemonItems.POKEMON_PACK)
                )
                .pattern("###")
                .pattern("#B#")
                .pattern("###")
                .define('#', Ingredient.of(Items.PAPER))
                .define('B', Ingredient.of(PokemonBundles.yellowBundleItem()))
                .build();

        ResourceKey<Recipe<?>> id = ResourceKey.create(
                Registries.RECIPE,
                Identifier.fromNamespaceAndPath(Pokemon_tcg_addon.MOD_ID, "pokemon_pack_jei")
        );
        registration.addRecipes(RecipeTypes.CRAFTING, List.of(new RecipeHolder<>(id, recipe)));
        Pokemon_tcg_addon.LOGGER.info("Registered Pokemon booster pack JEI crafting display");
    }
}
