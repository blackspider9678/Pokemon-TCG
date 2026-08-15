package com.spider.pokemon_tcg_addon.fabric;

import com.spider.pokemon_tcg_addon.client.Pokemon_tcg_addonClient;
import net.fabricmc.api.ClientModInitializer;

public final class PokemonTcgAddonFabricClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        Pokemon_tcg_addonClient.initClient();
        PokemonFabricClientNetworking.register();
    }
}
