package com.spider.pokemon_tcg_addon;

import com.spider.mtgcard.api.CardItemRegistry;
import com.spider.mtgcard.api.CardBackTextureRegistry;
import com.spider.pokemon_tcg_addon.deck.PokemonDeckActions;
import com.spider.pokemon_tcg_addon.item.PokemonItemGroup;
import com.spider.pokemon_tcg_addon.item.PokemonItems;
import com.spider.pokemon_tcg_addon.loot.PokemonLootInject;
import com.spider.pokemon_tcg_addon.net.PokemonPackets;
import com.spider.pokemon_tcg_addon.prize.PokemonPrizePools;
import com.spider.pokemon_tcg_addon.recipe.PokemonRecipes;
import com.spider.pokemon_tcg_addon.store.PokemonCardStoreProvider;
import com.spider.mtgcard.api.CardSearchProviderRegistry;
import com.spider.pokemon_tcg_addon.card.PokemonCardSearch;
import net.fabricmc.api.ModInitializer;
import net.minecraft.resources.Identifier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public class Pokemon_tcg_addon implements ModInitializer {
    public static final String MOD_ID = "pokemon_tcg_addon";
    public static final String GAME_ID = "pokemon";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

    @Override
    public void onInitialize() {
        PokemonItems.initialize();
        CardItemRegistry.register(GAME_ID, PokemonItems.POKEMON_CARD);
        CardBackTextureRegistry.registerItem(PokemonItems.POKEMON_CARD,
                Identifier.fromNamespaceAndPath(MOD_ID, "textures/item/pokemon_card.png"));
        PokemonLootInject.init();
        PokemonRecipes.register();
        PokemonItemGroup.register();
        PokemonDeckActions.register();
        PokemonCardStoreProvider.register();
        CardSearchProviderRegistry.register(new CardSearchProviderRegistry.Provider() {
            public String game() { return GAME_ID; }
            public boolean matches(net.minecraft.world.item.ItemStack stack, String query) { return PokemonCardSearch.matches(stack, query); }
        });
        PokemonPackets.registerTypes();
        PokemonPackets.registerServerReceivers();
        PokemonPrizePools.registerDeckboxRemovalCallback();
    }
}
