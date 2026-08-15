package com.spider.pokemon_tcg_addon.fabric;

import com.spider.pokemon_tcg_addon.net.PokemonPackets;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;

public final class PokemonFabricNetworking {
    private static boolean registered;

    public static void register() {
        if (registered) return;
        registered = true;

        PayloadTypeRegistry.clientboundPlay().register(PokemonPackets.PrizePoolOpenS2C.ID, PokemonPackets.PrizePoolOpenS2C.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(PokemonPackets.PrizePoolDrawC2S.ID, PokemonPackets.PrizePoolDrawC2S.CODEC);
        PokemonPackets.setServerSender(ServerPlayNetworking::send);

        ServerPlayNetworking.registerGlobalReceiver(PokemonPackets.PrizePoolDrawC2S.ID, (payload, ctx) ->
                ctx.server().execute(() -> PokemonPackets.handlePrizePoolDraw(ctx.player(), payload))
        );
    }

    private PokemonFabricNetworking() {
    }
}
