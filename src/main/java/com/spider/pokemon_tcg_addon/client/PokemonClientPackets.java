package com.spider.pokemon_tcg_addon.client;

import com.spider.pokemon_tcg_addon.client.gui.PrizePoolScreen;
import com.spider.pokemon_tcg_addon.net.PokemonPackets;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;

public final class PokemonClientPackets {
    public static void registerClientReceivers() {
        ClientPlayNetworking.registerGlobalReceiver(PokemonPackets.PrizePoolOpenS2C.ID, (payload, ctx) ->
                ctx.client().execute(() -> {
                    Minecraft client = Minecraft.getInstance();
                    client.setScreen(new PrizePoolScreen(payload.pos(), payload.cards()));
                })
        );
    }

    private PokemonClientPackets() {
    }
}
