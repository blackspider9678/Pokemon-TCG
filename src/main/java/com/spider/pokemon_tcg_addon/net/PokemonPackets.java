package com.spider.pokemon_tcg_addon.net;

import com.spider.mtgcard.deckcontrol.DeckControlBlockEntity;
import com.spider.pokemon_tcg_addon.Pokemon_tcg_addon;
import com.spider.pokemon_tcg_addon.prize.PokemonPrizePools;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public final class PokemonPackets {
    private static ServerSender serverSender = (player, payload) ->
            Pokemon_tcg_addon.LOGGER.warn("No packet sender registered for {}", payload.type().id());

    public record PrizePoolOpenS2C(BlockPos pos, List<ItemStack> cards) implements CustomPacketPayload {
        public static final Type<PrizePoolOpenS2C> ID = new Type<>(
                Identifier.fromNamespaceAndPath(Pokemon_tcg_addon.MOD_ID, "prize_pool_open")
        );
        public static final StreamCodec<RegistryFriendlyByteBuf, PrizePoolOpenS2C> CODEC =
                StreamCodec.of(
                        (buf, payload) -> {
                            buf.writeBlockPos(payload.pos());
                            buf.writeVarInt(payload.cards().size());
                            for (ItemStack stack : payload.cards()) {
                                ItemStack.STREAM_CODEC.encode(buf, stack);
                            }
                        },
                        buf -> {
                            BlockPos pos = buf.readBlockPos();
                            int size = Math.max(0, Math.min(6, buf.readVarInt()));
                            ArrayList<ItemStack> cards = new ArrayList<>(size);
                            for (int i = 0; i < size; i++) {
                                cards.add(ItemStack.STREAM_CODEC.decode(buf));
                            }
                            return new PrizePoolOpenS2C(pos, cards);
                        }
                );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }
    }

    public record PrizePoolDrawC2S(BlockPos pos, int selectedMask) implements CustomPacketPayload {
        public static final Type<PrizePoolDrawC2S> ID = new Type<>(
                Identifier.fromNamespaceAndPath(Pokemon_tcg_addon.MOD_ID, "prize_pool_draw")
        );
        public static final StreamCodec<RegistryFriendlyByteBuf, PrizePoolDrawC2S> CODEC =
                StreamCodec.of(
                        (buf, payload) -> {
                            buf.writeBlockPos(payload.pos());
                            buf.writeVarInt(payload.selectedMask());
                        },
                        buf -> new PrizePoolDrawC2S(buf.readBlockPos(), buf.readVarInt())
                );

        @Override
        public Type<? extends CustomPacketPayload> type() {
            return ID;
        }
    }

    public static synchronized void setServerSender(ServerSender sender) {
        serverSender = sender == null ? serverSender : sender;
    }

    public static void handlePrizePoolDraw(ServerPlayer player, PrizePoolDrawC2S payload) {
        if (player == null || payload == null) return;
        if (!(player.level() instanceof ServerLevel)) return;
        PokemonPrizePools.drawPrizeCards(player, payload.pos(), payload.selectedMask());
    }

    public static void sendPrizePoolScreen(ServerPlayer player, DeckControlBlockEntity deckControl) {
        PokemonPrizePools.openPrizePool(player, deckControl);
    }

    public static void sendPrizePoolScreen(ServerPlayer player, BlockPos pos, List<ItemStack> cards) {
        if (player == null || pos == null || cards == null || cards.isEmpty()) return;
        ArrayList<ItemStack> copies = new ArrayList<>();
        for (ItemStack stack : cards) {
            if (stack == null || stack.isEmpty()) continue;
            copies.add(stack.copyWithCount(1));
        }
        if (copies.isEmpty()) return;
        serverSender.send(player, new PrizePoolOpenS2C(pos, List.copyOf(copies)));
    }

    @FunctionalInterface
    public interface ServerSender {
        void send(ServerPlayer player, PrizePoolOpenS2C payload);
    }

    private PokemonPackets() {
    }
}
