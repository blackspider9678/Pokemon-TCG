package com.spider.pokemon_tcg_addon.store;

import com.spider.mtgcard.api.CardStoreProviderRegistry;
import com.spider.pokemon_tcg_addon.Pokemon_tcg_addon;
import com.spider.pokemon_tcg_addon.card.PokemonCardRepository;
import com.spider.pokemon_tcg_addon.card.PokemonCardPrices;
import com.spider.pokemon_tcg_addon.card.PokemonCardStackBuilder;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public final class PokemonCardStoreProvider implements CardStoreProviderRegistry.Provider {
    public static void register() {
        CardStoreProviderRegistry.register(new PokemonCardStoreProvider());
    }

    @Override
    public String game() {
        return Pokemon_tcg_addon.GAME_ID;
    }

    @Override
    public Component label() {
        return Component.literal("Pokemon");
    }

    @Override
    public CompletableFuture<CardStoreProviderRegistry.SearchResult> search(
            CardStoreProviderRegistry.SearchContext ctx,
            String query
    ) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                PokemonCardRepository.SearchResult result =
                        PokemonCardRepository.searchCards(ctx.server(), query, 1, 1);
                if (result.cards().isEmpty()) {
                    return CardStoreProviderRegistry.SearchResult.noMatch("No Pokemon card found.");
                }

                PokemonCardRepository.Card card = result.cards().getFirst();
                ItemStack stack = PokemonCardStackBuilder.build(ctx.server(), card, false);
                return new CardStoreProviderRegistry.SearchResult(
                        true,
                        card.name(),
                        card.setCode(),
                        card.number(),
                        "Resolved",
                        stack
                );
            } catch (Exception ex) {
                Pokemon_tcg_addon.LOGGER.warn("Pokemon Card Store single search failed for '{}'", query, ex);
                return CardStoreProviderRegistry.SearchResult.noMatch("Pokemon search failed.");
            }
        });
    }

    @Override
    public CompletableFuture<CardStoreProviderRegistry.SearchPrintsResult> searchPrints(
            CardStoreProviderRegistry.SearchContext ctx,
            String query,
            int page,
            int pageSize
    ) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                PokemonCardRepository.SearchResult result =
                        PokemonCardRepository.searchCards(ctx.server(), query, page, pageSize);
                ArrayList<CardStoreProviderRegistry.PrintEntry> entries = new ArrayList<>();
                for (PokemonCardRepository.Card card : result.cards()) {
                    ItemStack stack = PokemonCardStackBuilder.build(ctx.server(), card, false);
                    if (stack.isEmpty()) continue;
                    entries.add(new CardStoreProviderRegistry.PrintEntry(
                            card.setCode(),
                            card.number(),
                            stack,
                            priceItems(ctx, card)
                    ));
                }

                String message = entries.isEmpty()
                        ? "No Pokemon cards found."
                        : "Loaded " + entries.size() + " Pokemon results.";
                return new CardStoreProviderRegistry.SearchPrintsResult(
                        !entries.isEmpty(),
                        message,
                        result.canonicalName(),
                        result.page(),
                        result.total(),
                        result.hasMore(),
                        entries
                );
            } catch (Exception ex) {
                Pokemon_tcg_addon.LOGGER.warn("Pokemon Card Store print search failed for '{}'", query, ex);
                return CardStoreProviderRegistry.SearchPrintsResult.empty("Pokemon search failed.", page);
            }
        });
    }

    @Override
    public CompletableFuture<CardStoreProviderRegistry.ImportDeckResult> importDeck(
            CardStoreProviderRegistry.SearchContext ctx,
            List<CardStoreProviderRegistry.ImportLine> lines
    ) {
        return CompletableFuture.supplyAsync(() -> {
            ArrayList<CardStoreProviderRegistry.ImportEntry> entries = new ArrayList<>();
            if (lines != null) {
                for (CardStoreProviderRegistry.ImportLine line : lines) {
                    PokemonCardRepository.Card card = resolveCard(ctx, line.set(), line.collectorNumber());
                    if (card == null) continue;
                    ItemStack stack = PokemonCardStackBuilder.build(ctx.server(), card, false);
                    if (stack.isEmpty()) continue;
                    entries.add(new CardStoreProviderRegistry.ImportEntry(
                            card.setCode(),
                            card.number(),
                            line.qty(),
                            stack,
                            priceItems(ctx, card)
                    ));
                }
            }

            String message = entries.isEmpty()
                    ? "Imported 0 Pokemon lines."
                    : "Imported " + entries.size() + " Pokemon lines.";
            return new CardStoreProviderRegistry.ImportDeckResult(!entries.isEmpty(), message, entries);
        });
    }

    @Override
    public CompletableFuture<CardStoreProviderRegistry.PurchaseResult> preparePurchase(
            CardStoreProviderRegistry.SearchContext ctx,
            List<CardStoreProviderRegistry.PurchaseLine> lines
    ) {
        return CompletableFuture.supplyAsync(() -> {
            ArrayList<CardStoreProviderRegistry.PurchaseEntry> entries = new ArrayList<>();
            if (lines != null) {
                for (CardStoreProviderRegistry.PurchaseLine line : lines) {
                    PokemonCardRepository.Card card = resolveCard(ctx, line.set(), line.collectorNumber());
                    if (card == null) continue;
                    ItemStack stack = PokemonCardStackBuilder.build(ctx.server(), card, false);
                    if (stack.isEmpty()) continue;
                    entries.add(new CardStoreProviderRegistry.PurchaseEntry(
                            stack,
                            line.qty(),
                            priceItems(ctx, card)
                    ));
                }
            }

            String message = entries.isEmpty()
                    ? "No Pokemon cards could be resolved."
                    : "Resolved " + entries.size() + " Pokemon purchase lines.";
            return new CardStoreProviderRegistry.PurchaseResult(!entries.isEmpty(), message, entries);
        });
    }

    private static PokemonCardRepository.Card resolveCard(
            CardStoreProviderRegistry.SearchContext ctx,
            String set,
            String collectorNumber
    ) {
        try {
            return PokemonCardRepository.findBySetAndNumber(ctx.server(), set, collectorNumber);
        } catch (Exception ex) {
            Pokemon_tcg_addon.LOGGER.warn("Pokemon Card Store exact lookup failed for {}/{}", set, collectorNumber, ex);
            return null;
        }
    }

    private static long priceItems(CardStoreProviderRegistry.SearchContext ctx, PokemonCardRepository.Card card) {
        return PokemonCardPrices.currencyItems(ctx.server(), card, false);
    }

    private PokemonCardStoreProvider() {
    }
}
