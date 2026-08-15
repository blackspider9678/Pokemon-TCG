package com.spider.pokemon_tcg_addon;

import com.spider.pokemon_tcg_addon.deck.PokemonDeckActions;
import com.spider.pokemon_tcg_addon.prize.PokemonPrizePools;
import com.spider.pokemon_tcg_addon.store.PokemonCardStoreProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Pokemon_tcg_addon {
    public static final String MOD_ID = "pokemon_tcg_addon";
    public static final String GAME_ID = "pokemon";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    private static boolean initialized;

    public static synchronized void initCommon() {
        if (initialized) return;
        initialized = true;

        PokemonDeckActions.register();
        PokemonCardStoreProvider.register();
        PokemonPrizePools.registerDeckboxRemovalCallback();
    }

    private Pokemon_tcg_addon() {
    }
}
