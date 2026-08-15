package com.spider.pokemon_tcg_addon.prize;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.spider.mtgcard.api.DeckboxRemovalCallbackRegistry;
import com.spider.mtgcard.deckbox.DeckboxBlockEntity;
import com.spider.mtgcard.deckcontrol.DeckControlBlockEntity;
import com.spider.pokemon_tcg_addon.net.PokemonPackets;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class PokemonPrizePools extends SavedData {
    private static final String KEY = "pokemon_tcg_addon_prize_pools";
    private static boolean deckboxCallbackRegistered = false;

    private final Map<String, Pool> pools = new LinkedHashMap<>();

    public PokemonPrizePools() {
    }

    private PokemonPrizePools(Map<String, Pool> pools) {
        if (pools != null) this.pools.putAll(pools);
    }

    private Map<String, Pool> toMap() {
        return pools;
    }

    private static final Codec<PokemonPrizePools> CODEC =
            Codec.unboundedMap(Codec.STRING, Pool.CODEC)
                    .fieldOf("pools")
                    .xmap(PokemonPrizePools::new, PokemonPrizePools::toMap)
                    .codec();

    private static final SavedDataType<PokemonPrizePools> TYPE =
            new SavedDataType<>(
                    Identifier.fromNamespaceAndPath("pokemon_tcg_addon", KEY),
                    PokemonPrizePools::new,
                    CODEC,
                    null
            );

    public static PokemonPrizePools get(MinecraftServer server) {
        ServerLevel overworld = Objects.requireNonNull(server.getLevel(Level.OVERWORLD));
        return overworld.getDataStorage().computeIfAbsent(TYPE);
    }

    public static synchronized void registerDeckboxRemovalCallback() {
        if (deckboxCallbackRegistered) return;
        deckboxCallbackRegistered = true;
        DeckboxRemovalCallbackRegistry.register((level, pos, deckbox) -> {
            if (!(level instanceof ServerLevel serverLevel)) return;
            get(serverLevel.getServer()).returnPoolsForDeckbox(serverLevel, pos, deckbox);
        });
    }

    public static void setupPrizePool(ServerPlayer player, DeckControlBlockEntity deckControl) {
        if (player == null || deckControl == null) return;
        if (!deckControl.hasLinkedDeckbox()) {
            player.sendSystemMessage(Component.literal("Link a deckbox before creating a prize pool."), true);
            return;
        }

        MinecraftServer server = player.level().getServer();
        if (server == null) return;

        PokemonPrizePools state = get(server);
        String controllerKey = key(player.level(), deckControl.getBlockPos());
        if (state.pools.containsKey(controllerKey) && !state.returnPoolToDeckControl(deckControl, controllerKey)) {
            player.sendSystemMessage(Component.literal("Prize pool already exists and could not be returned."), true);
            return;
        }

        deckControl.shuffle();
        BlockPos deckboxPos = deckControl.getLinkedDeckboxPos();
        if (deckboxPos == null) {
            player.sendSystemMessage(Component.literal("No linked deckbox found."), true);
            return;
        }

        List<ItemStack> prizes = deckControl.takeTopCards(6);
        if (prizes.size() < 6) {
            deckControl.putCardsOnBottom(prizes);
            player.sendSystemMessage(Component.literal("The linked deck needs at least 6 cards for prizes."), true);
            return;
        }

        state.pools.put(controllerKey, new Pool(key(player.level(), deckboxPos), prizes));
        state.setDirty();
        player.sendSystemMessage(Component.literal("Prize pool created."), true);
    }

    public static List<ItemStack> cardsFor(ServerPlayer player, BlockPos controllerPos) {
        if (player == null || controllerPos == null) return List.of();
        MinecraftServer server = player.level().getServer();
        if (server == null) return List.of();
        Pool pool = get(server).pools.get(key(player.level(), controllerPos));
        return pool == null ? List.of() : pool.cards();
    }

    public static void openPrizePool(ServerPlayer player, DeckControlBlockEntity deckControl) {
        if (player == null || deckControl == null) return;
        List<ItemStack> cards = cardsFor(player, deckControl.getBlockPos());
        if (cards.isEmpty()) {
            player.sendSystemMessage(Component.literal("No prize pool has been created."), true);
            return;
        }
        PokemonPackets.sendPrizePoolScreen(player, deckControl.getBlockPos(), cards);
    }

    public static void drawPrizeCards(ServerPlayer player, BlockPos controllerPos, int selectedMask) {
        if (player == null || controllerPos == null || selectedMask == 0) return;

        MinecraftServer server = player.level().getServer();
        if (server == null) return;

        PokemonPrizePools state = get(server);
        String controllerKey = key(player.level(), controllerPos);
        Pool pool = state.pools.get(controllerKey);
        if (pool == null || pool.cards().isEmpty()) return;

        ArrayList<ItemStack> remaining = new ArrayList<>(pool.cards());
        ArrayList<ItemStack> drawn = new ArrayList<>();

        for (int i = remaining.size() - 1; i >= 0; i--) {
            if (((selectedMask >> i) & 1) == 0) continue;
            drawn.add(remaining.remove(i));
        }

        if (drawn.isEmpty()) return;
        for (ItemStack stack : drawn) {
            giveOrDrop(player, stack);
        }

        if (remaining.isEmpty()) {
            state.pools.remove(controllerKey);
        } else {
            state.pools.put(controllerKey, new Pool(pool.deckboxKey(), remaining));
        }
        state.setDirty();
        player.sendSystemMessage(Component.literal("Drew " + drawn.size() + " prize card(s)."), true);
    }

    public static void resetDeck(ServerPlayer player, DeckControlBlockEntity deckControl) {
        if (player == null || deckControl == null) return;
        if (!deckControl.hasLinkedDeckbox()) {
            player.sendSystemMessage(Component.literal("Link a deckbox before resetting the deck."), true);
            return;
        }

        int returnedPrizes = returnPrizePoolToDeckControl(player, deckControl);
        deckControl.resetDeck(player);
        deckControl.shuffle();

        if (returnedPrizes > 0) {
            player.sendSystemMessage(Component.literal("Reset deck and returned " + returnedPrizes + " prize card(s)."), true);
        } else {
            player.sendSystemMessage(Component.literal("Reset deck."), true);
        }
    }

    private static int returnPrizePoolToDeckControl(ServerPlayer player, DeckControlBlockEntity deckControl) {
        MinecraftServer server = player.level().getServer();
        if (server == null) return 0;

        PokemonPrizePools state = get(server);
        String controllerKey = key(player.level(), deckControl.getBlockPos());
        Pool pool = state.pools.get(controllerKey);
        if (pool == null || pool.cards().isEmpty()) {
            if (pool != null) {
                state.pools.remove(controllerKey);
                state.setDirty();
            }
            return 0;
        }

        int count = pool.cards().size();
        deckControl.putCardsOnBottom(pool.cards());
        state.pools.remove(controllerKey);
        state.setDirty();
        return count;
    }

    private boolean returnPoolToDeckControl(DeckControlBlockEntity deckControl, String controllerKey) {
        Pool pool = pools.get(controllerKey);
        if (pool == null || pool.cards().isEmpty()) {
            pools.remove(controllerKey);
            setDirty();
            return true;
        }
        if (!deckControl.hasLinkedDeckbox()) return false;

        deckControl.putCardsOnBottom(pool.cards());
        pools.remove(controllerKey);
        setDirty();
        return true;
    }

    private void returnPoolsForDeckbox(ServerLevel level, BlockPos deckboxPos, DeckboxBlockEntity deckbox) {
        if (level == null || deckboxPos == null || deckbox == null) return;
        String deckboxKey = key(level, deckboxPos);
        boolean changed = false;

        Iterator<Map.Entry<String, Pool>> it = pools.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<String, Pool> entry = it.next();
            Pool pool = entry.getValue();
            if (pool == null || !deckboxKey.equals(pool.deckboxKey())) continue;

            List<ItemStack> leftovers = insertIntoDeckbox(deckbox, pool.cards());
            for (ItemStack leftover : leftovers) {
                dropAt(level, deckboxPos, leftover);
            }
            it.remove();
            changed = true;
        }

        if (changed) {
            deckbox.sync();
            setDirty();
        }
    }

    private static List<ItemStack> insertIntoDeckbox(DeckboxBlockEntity deckbox, List<ItemStack> stacks) {
        ArrayList<ItemStack> leftovers = new ArrayList<>();
        if (stacks == null || stacks.isEmpty()) return leftovers;

        for (ItemStack stack : stacks) {
            if (stack == null || stack.isEmpty()) continue;
            ItemStack copy = stack.copy();
            boolean inserted = false;
            for (int slot = 0; slot < DeckboxBlockEntity.MAIN_SLOTS; slot++) {
                if (!deckbox.getStack(slot).isEmpty()) continue;
                deckbox.setStack(slot, copy);
                inserted = true;
                break;
            }
            if (!inserted) leftovers.add(copy);
        }
        return leftovers;
    }

    private static void giveOrDrop(ServerPlayer player, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        ItemStack copy = stack.copy();
        boolean added = player.getInventory().add(copy);
        player.getInventory().setChanged();
        if (!copy.isEmpty()) player.drop(copy, false);
        player.inventoryMenu.broadcastChanges();
        player.containerMenu.broadcastChanges();
    }

    private static void dropAt(ServerLevel level, BlockPos pos, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        ItemEntity item = new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, stack.copy());
        item.setDefaultPickUpDelay();
        level.addFreshEntity(item);
    }

    private static String key(Level level, BlockPos pos) {
        if (level == null || pos == null) return "";
        return level.dimension().toString() + "|" + pos.asLong();
    }

    private record Pool(String deckboxKey, List<ItemStack> cards) {
        private static final Codec<Pool> CODEC = RecordCodecBuilder.create(instance -> instance.group(
                Codec.STRING.fieldOf("deckbox").forGetter(Pool::deckboxKey),
                ItemStack.CODEC.listOf().fieldOf("cards").forGetter(Pool::cards)
        ).apply(instance, Pool::new));

        private Pool {
            deckboxKey = deckboxKey == null ? "" : deckboxKey;
            cards = cleanCards(cards);
        }

        private static List<ItemStack> cleanCards(List<ItemStack> input) {
            if (input == null || input.isEmpty()) return List.of();
            ArrayList<ItemStack> out = new ArrayList<>();
            for (ItemStack stack : input) {
                if (stack == null || stack.isEmpty()) continue;
                out.add(stack.copyWithCount(1));
            }
            return List.copyOf(out);
        }
    }
}
