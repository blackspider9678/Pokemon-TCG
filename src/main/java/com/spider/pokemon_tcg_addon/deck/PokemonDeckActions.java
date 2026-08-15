package com.spider.pokemon_tcg_addon.deck;

import com.spider.mtgcard.api.DeckControlActionRegistry;
import com.spider.mtgcard.api.LifeFormatRegistry;
import com.spider.mtgcard.api.TcgGameRegistry;
import com.spider.pokemon_tcg_addon.Pokemon_tcg_addon;
import com.spider.pokemon_tcg_addon.net.PokemonPackets;
import com.spider.pokemon_tcg_addon.prize.PokemonPrizePools;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class PokemonDeckActions {
    public static final Identifier POKEMON_DRAW =
            Identifier.fromNamespaceAndPath(Pokemon_tcg_addon.MOD_ID, "deck_draw");
    public static final Identifier POKEMON_SHUFFLE =
            Identifier.fromNamespaceAndPath(Pokemon_tcg_addon.MOD_ID, "deck_shuffle");
    public static final Identifier POKEMON_SHUFFLE_PRIZES =
            Identifier.fromNamespaceAndPath(Pokemon_tcg_addon.MOD_ID, "deck_shuffle_prize_pool");
    public static final Identifier POKEMON_PRIZES =
            Identifier.fromNamespaceAndPath(Pokemon_tcg_addon.MOD_ID, "deck_prize_pool");
    public static final Identifier POKEMON_RESET =
            Identifier.fromNamespaceAndPath(Pokemon_tcg_addon.MOD_ID, "deck_reset");

    public static void register() {
        TcgGameRegistry.register(Pokemon_tcg_addon.GAME_ID, Component.literal("Pokemon"));
        LifeFormatRegistry.registerSimple(
                Pokemon_tcg_addon.GAME_ID,
                Identifier.fromNamespaceAndPath(Pokemon_tcg_addon.MOD_ID, "prize_pool"),
                Component.literal("Prize Pool"),
                6,
                100
        );

        DeckControlActionRegistry.register(DeckControlActionRegistry.simple(
                Pokemon_tcg_addon.GAME_ID,
                POKEMON_DRAW,
                Component.literal("Draw"),
                10,
                ctx -> ctx.deckControl().drawTopAndEject()
        ));
        DeckControlActionRegistry.register(DeckControlActionRegistry.simple(
                Pokemon_tcg_addon.GAME_ID,
                POKEMON_SHUFFLE,
                Component.literal("Shuffle"),
                20,
                ctx -> ctx.deckControl().shuffle()
        ));
        DeckControlActionRegistry.register(DeckControlActionRegistry.simple(
                Pokemon_tcg_addon.GAME_ID,
                POKEMON_SHUFFLE_PRIZES,
                Component.literal("Shuffle + Prize Pool"),
                30,
                ctx -> PokemonPrizePools.setupPrizePool(ctx.player(), ctx.deckControl())
        ));
        DeckControlActionRegistry.register(DeckControlActionRegistry.simple(
                Pokemon_tcg_addon.GAME_ID,
                POKEMON_PRIZES,
                Component.literal("Prize Pool"),
                40,
                ctx -> PokemonPackets.sendPrizePoolScreen(ctx.player(), ctx.deckControl())
        ));
        DeckControlActionRegistry.register(DeckControlActionRegistry.simple(
                Pokemon_tcg_addon.GAME_ID,
                POKEMON_RESET,
                Component.literal("Reset Deck"),
                50,
                ctx -> PokemonPrizePools.resetDeck(ctx.player(), ctx.deckControl())
        ));
    }

    private PokemonDeckActions() {
    }
}
