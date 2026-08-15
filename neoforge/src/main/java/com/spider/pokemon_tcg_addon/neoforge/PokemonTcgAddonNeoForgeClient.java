package com.spider.pokemon_tcg_addon.neoforge;

import com.spider.pokemon_tcg_addon.client.PokemonClientPackets;
import com.spider.pokemon_tcg_addon.client.Pokemon_tcg_addonClient;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

public final class PokemonTcgAddonNeoForgeClient {
    public static void register(IEventBus modBus) {
        Pokemon_tcg_addonClient.initClient();
        PokemonClientPackets.setClientSender(payload -> ClientPacketDistributor.sendToServer(payload));
    }

    private PokemonTcgAddonNeoForgeClient() {
    }
}
