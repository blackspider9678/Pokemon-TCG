package com.spider.pokemon_tcg_addon.recipe;

import com.mojang.serialization.MapCodec;
import com.spider.pokemon_tcg_addon.item.PokemonBundles;
import com.spider.pokemon_tcg_addon.item.PokemonItems;
import com.spider.pokemon_tcg_addon.item.PokemonPackItem;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

public class PokemonPackRecipe extends CustomRecipe {
    public static final MapCodec<PokemonPackRecipe> CODEC = MapCodec.unit(PokemonPackRecipe::new);
    public static final StreamCodec<RegistryFriendlyByteBuf, PokemonPackRecipe> STREAM_CODEC =
            StreamCodec.unit(new PokemonPackRecipe());

    @Override
    public boolean matches(CraftingInput input, Level level) {
        return findCenterYellowBundle(input) != null && hasPaperRing(input);
    }

    @Override
    public ItemStack assemble(CraftingInput input) {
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
    public RecipeSerializer<PokemonPackRecipe> getSerializer() {
        return PokemonRecipes.POKEMON_PACK;
    }

    private static ItemStack findCenterYellowBundle(CraftingInput input) {
        if (input == null || input.width() != 3 || input.height() != 3) return null;
        ItemStack center = input.getItem(1, 1);
        return PokemonBundles.isYellowBundle(center) ? center : null;
    }

    private static boolean hasPaperRing(CraftingInput input) {
        if (input == null || input.width() != 3 || input.height() != 3) return false;

        for (int y = 0; y < 3; y++) {
            for (int x = 0; x < 3; x++) {
                if (x == 1 && y == 1) continue;
                if (!input.getItem(x, y).is(net.minecraft.world.item.Items.PAPER)) return false;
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
