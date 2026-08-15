package com.spider.pokemon_tcg_addon.neoforge;

import com.spider.pokemon_tcg_addon.Pokemon_tcg_addon;
import com.spider.pokemon_tcg_addon.loot.NeoForgePokemonLootInject;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;

@Mod(Pokemon_tcg_addon.MOD_ID)
public final class PokemonTcgAddonNeoForge {
    public PokemonTcgAddonNeoForge(IEventBus modBus) {
        Pokemon_tcg_addon.LOGGER.info("[PokemonTCGAddonNeoForge] bootstrap");

        PokemonNeoForgeRegistries.register(modBus);
        Pokemon_tcg_addon.initCommon();
        PokemonNeoForgeNetworking.configureServerSender();
        modBus.addListener(PokemonNeoForgeNetworking::registerPayloads);

        NeoForge.EVENT_BUS.addListener(NeoForgePokemonLootInject::onLootTableLoad);

        if (FMLEnvironment.getDist() == Dist.CLIENT) {
            PokemonTcgAddonNeoForgeClient.register(modBus);
        }
    }
}
