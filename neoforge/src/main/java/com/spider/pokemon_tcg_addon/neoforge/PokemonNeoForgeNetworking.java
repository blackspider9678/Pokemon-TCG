package com.spider.pokemon_tcg_addon.neoforge;

import com.spider.pokemon_tcg_addon.Pokemon_tcg_addon;
import com.spider.pokemon_tcg_addon.net.PokemonPackets;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class PokemonNeoForgeNetworking {
    public static void configureServerSender() {
        PokemonPackets.setServerSender((player, payload) -> PacketDistributor.sendToPlayer(player, payload));
    }

    public static void registerPayloads(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(Pokemon_tcg_addon.MOD_ID);

        registrar.playToClient(
                PokemonPackets.PrizePoolOpenS2C.ID,
                PokemonPackets.PrizePoolOpenS2C.CODEC,
                (payload, context) -> context.enqueueWork(() -> handleClientPrizePoolOpen(payload))
        );
        registrar.playToServer(
                PokemonPackets.PrizePoolDrawC2S.ID,
                PokemonPackets.PrizePoolDrawC2S.CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    if (context.player() instanceof ServerPlayer player) {
                        PokemonPackets.handlePrizePoolDraw(player, payload);
                    }
                })
        );
    }

    private static void handleClientPrizePoolOpen(PokemonPackets.PrizePoolOpenS2C payload) {
        try {
            Class<?> handler = Class.forName("com.spider.pokemon_tcg_addon.client.PokemonClientPackets");
            handler.getMethod("openPrizePoolScreen", PokemonPackets.PrizePoolOpenS2C.class).invoke(null, payload);
        } catch (ReflectiveOperationException error) {
            Pokemon_tcg_addon.LOGGER.warn("Failed to open Pokemon prize pool screen", error);
        }
    }

    private PokemonNeoForgeNetworking() {
    }
}
