package com.spider.pokemon_tcg_addon.fabric;

import com.spider.pokemon_tcg_addon.client.PokemonClientPackets;
import com.spider.pokemon_tcg_addon.net.PokemonPackets;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;

public final class PokemonFabricClientNetworking {
    private static boolean registered;

    public static void register() {
        if (registered) return;
        registered = true;

        PokemonClientPackets.setClientSender(ClientPlayNetworking::send);
        ClientPlayNetworking.registerGlobalReceiver(PokemonPackets.PrizePoolOpenS2C.ID, (payload, ctx) ->
                ctx.client().execute(() -> PokemonClientPackets.openPrizePoolScreen(payload))
        );
    }

    private PokemonFabricClientNetworking() {
    }
}
