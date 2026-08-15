package com.spider.pokemon_tcg_addon.client;

import com.spider.pokemon_tcg_addon.client.gui.PrizePoolScreen;
import com.spider.pokemon_tcg_addon.net.PokemonPackets;
import net.minecraft.core.BlockPos;
import net.minecraft.client.Minecraft;

public final class PokemonClientPackets {
    private static ClientSender clientSender = payload -> {
    };

    public static synchronized void setClientSender(ClientSender sender) {
        if (sender != null) clientSender = sender;
    }

    public static void openPrizePoolScreen(PokemonPackets.PrizePoolOpenS2C payload) {
        if (payload == null) return;
        Minecraft client = Minecraft.getInstance();
        client.gui.setScreen(new PrizePoolScreen(payload.pos(), payload.cards()));
    }

    public static void sendPrizePoolDraw(BlockPos pos, int selectedMask) {
        clientSender.send(new PokemonPackets.PrizePoolDrawC2S(pos, selectedMask));
    }

    @FunctionalInterface
    public interface ClientSender {
        void send(PokemonPackets.PrizePoolDrawC2S payload);
    }

    private PokemonClientPackets() {
    }
}
