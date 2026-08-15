package com.spider.pokemon_tcg_addon.recipe;

import com.spider.pokemon_tcg_addon.item.PokemonItems;
import com.spider.pokemon_tcg_addon.item.PokemonPackItem;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.item.crafting.ShapedRecipePattern;
import net.minecraft.world.level.Level;

import java.util.Map;

public class PokemonPackRecipe extends ShapedRecipe {
    private static final ShapedRecipePattern PATTERN = ShapedRecipePattern.of(
            Map.of(
                    '#', Ingredient.of(Items.PAPER),
                    'B', Ingredient.of(Items.YELLOW_BUNDLE)
            ),
            "###",
            "#B#",
            "###"
    );

    public PokemonPackRecipe(CraftingBookCategory category) {
        super("", category, PATTERN, new ItemStack(PokemonItems.POKEMON_PACK));
    }

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return super.matches(input, level);
    }

    @Override
    public ItemStack assemble(CraftingInput input, HolderLookup.Provider registries) {
        ItemStack bundle = findCenterYellowBundle(input);
        if (bundle == null || !hasPaperRing(input)) return ItemStack.EMPTY;

        ItemStack result = new ItemStack(PokemonItems.POKEMON_PACK);
        String set = PokemonPackItem.detectPackSet(bundle);
        if (set != null && !set.isBlank()) {
            writeSet(result, set);

            Component customName = bundle.getCustomName();
            if (customName != null) {
                result.set(DataComponents.CUSTOM_NAME, customName.copy());
            }
        }
        return result;
    }

    @Override
    public RecipeSerializer<? extends PokemonPackRecipe> getSerializer() {
        return PokemonRecipes.POKEMON_PACK;
    }

    private static ItemStack findCenterYellowBundle(CraftingInput input) {
        if (input == null || input.width() != 3 || input.height() != 3) return null;
        ItemStack center = input.getItem(1, 1);
        return center.is(Items.YELLOW_BUNDLE) ? center : null;
    }

    private static boolean hasPaperRing(CraftingInput input) {
        if (input == null || input.width() != 3 || input.height() != 3) return false;

        for (int y = 0; y < 3; y++) {
            for (int x = 0; x < 3; x++) {
                if (x == 1 && y == 1) continue;
                if (!input.getItem(x, y).is(Items.PAPER)) return false;
            }
        }
        return true;
    }

    private static void writeSet(ItemStack stack, String set) {
        var comp = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag root = comp.copyTag();

        CompoundTag pokemonPack = root.getCompound("pokemon_pack").orElseGet(CompoundTag::new);
        pokemonPack.putString("set", set);
        root.put("pokemon_pack", pokemonPack);

        CompoundTag mtgPack = root.getCompound("mtg_pack").orElseGet(CompoundTag::new);
        mtgPack.putString("set", set);
        root.put("mtg_pack", mtgPack);

        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(root));
    }
}
