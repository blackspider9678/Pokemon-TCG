package com.spider.pokemon_tcg_addon.fabric;

import com.spider.pokemon_tcg_addon.Pokemon_tcg_addon;
import net.fabricmc.api.ModInitializer;

public final class PokemonTcgAddonFabric implements ModInitializer {
    @Override
    public void onInitialize() {
        Pokemon_tcg_addon.LOGGER.info("[PokemonTCGAddonFabric] init");
        PokemonFabricRegistries.register();
        Pokemon_tcg_addon.initCommon();
        PokemonFabricNetworking.register();
        PokemonLootInject.init();
    }
}
