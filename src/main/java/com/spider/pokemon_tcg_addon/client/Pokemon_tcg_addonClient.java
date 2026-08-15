package com.spider.pokemon_tcg_addon.client;

import net.fabricmc.api.ClientModInitializer;

public class Pokemon_tcg_addonClient implements ClientModInitializer {

    @Override
    public void onInitializeClient() {
        PokemonClientPackets.registerClientReceivers();
    }
}
