package com.spider.pokemon_tcg_addon.item;

import com.spider.mtgcard.content.pack.PackGenerator;
import com.spider.mtgcard.content.pack.PackOpenManager;
import com.spider.pokemon_tcg_addon.Pokemon_tcg_addon;
import com.spider.pokemon_tcg_addon.pack.PokemonPackGenerator;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;

public class PokemonPackItem extends Item {
    private static final Pattern SET_BRACKETS = Pattern.compile("\\[([A-Za-z0-9_-]{2,12})]", Pattern.CASE_INSENSITIVE);

    public PokemonPackItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult use(Level world, Player user, InteractionHand hand) {
        if (world.isClientSide()) return InteractionResult.SUCCESS;
        if (!(user instanceof ServerPlayer player)) return InteractionResult.PASS;

        if (PackOpenManager.isActive(player)) {
            player.sendSystemMessage(Component.literal("You're already opening a pack."), true);
            return InteractionResult.FAIL;
        }

        ItemStack stack = user.getItemInHand(hand);
        String desiredSet = detectPackSet(stack);
        String uid = ensurePackUid(stack);

        ItemStack refundOne = player.isCreative() ? ItemStack.EMPTY : stack.copy();
        if (!refundOne.isEmpty()) refundOne.setCount(1);

        int preferredReturnSlot = hand == InteractionHand.OFF_HAND
                ? Inventory.SLOT_OFFHAND
                : player.getInventory().getSelectedSlot();

        if (!PackOpenManager.tryStart(player, uid, refundOne, preferredReturnSlot)) {
            player.sendSystemMessage(Component.literal("You're already opening a pack."), true);
            return InteractionResult.FAIL;
        }

        if (!player.isCreative()) stack.shrink(1);

        PokemonPackGenerator.openPackAsync(((ServerLevel) world).getServer(), player, desiredSet);
        player.playSound(SoundEvents.UI_TOAST_IN, 1f, 1f);
        return InteractionResult.SUCCESS;
    }

    private static String ensurePackUid(ItemStack stack) {
        var comp = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY);
        CompoundTag root = comp.copyTag();
        CompoundTag tag = root.getCompound("pokemon_pack").orElseGet(CompoundTag::new);

        String uid = tag.getString("uid").orElse("");
        if (uid.isBlank()) {
            uid = UUID.randomUUID().toString();
            tag.putString("uid", uid);
            root.put("pokemon_pack", tag);

            CompoundTag mtgPack = root.getCompound("mtg_pack").orElseGet(CompoundTag::new);
            mtgPack.putString("uid", uid);
            root.put("mtg_pack", mtgPack);

            stack.set(DataComponents.CUSTOM_DATA, CustomData.of(root));
        }
        return uid;
    }

    public static String detectPackSet(ItemStack packItem) {
        if (packItem == null || packItem.isEmpty()) return null;

        String display = packItem.getHoverName().getString().replaceAll("§.", "").trim();
        var matcher = SET_BRACKETS.matcher(display);
        if (matcher.find()) return matcher.group(1).toLowerCase(Locale.ROOT);

        String bare = display.trim();
        if (bare.matches("^[A-Za-z0-9_-]{2,12}$")) return bare.toLowerCase(Locale.ROOT);

        var comp = packItem.get(DataComponents.CUSTOM_DATA);
        if (comp != null) {
            CompoundTag root = comp.copyTag();
            CompoundTag tag = root.getCompound("pokemon_pack").orElse(null);
            if (tag != null) {
                String set = tag.getString("set").orElse("");
                if (!set.isBlank()) return set.trim().toLowerCase(Locale.ROOT);
            }
        }

        try {
            String mtgDetected = PackGenerator.detectPackSetPublic(packItem);
            if (mtgDetected != null && !mtgDetected.isBlank()) return mtgDetected;
        } catch (Throwable ignored) {
        }

        return null;
    }
}
