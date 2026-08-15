package com.spider.pokemon_tcg_addon.pack;

import com.spider.mtgcard.content.pack.PackOpenManager;
import com.spider.mtgcard.net.ModPayloads;
import com.spider.pokemon_tcg_addon.Pokemon_tcg_addon;
import com.spider.pokemon_tcg_addon.item.PokemonBundles;
import com.spider.pokemon_tcg_addon.card.PokemonCardRepository;
import com.spider.pokemon_tcg_addon.card.PokemonCardStackBuilder;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.component.BundleContents;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.concurrent.CompletableFuture;
import java.util.function.Predicate;

public final class PokemonPackGenerator {
    private static final int TOTAL_CARDS = 11;

    public static void openPackAsync(MinecraftServer server, ServerPlayer player, String desiredSet) {
        PackOpenManager.Active active = PackOpenManager.get(player);
        CompletableFuture
                .supplyAsync(() -> buildPack(server, player, desiredSet, active))
                .whenComplete((cards, error) -> server.execute(() -> finishPack(server, player, active, cards, error)));
    }

    private static List<ItemStack> buildPack(MinecraftServer server, ServerPlayer player, String desiredSet,
                                             PackOpenManager.Active active) {
        Random random = new Random();
        ArrayList<ItemStack> out = new ArrayList<>(TOTAL_CARDS);
        try {
            PokemonPackOdds.Profile profile = PokemonPackOdds.profileForSet(desiredSet);
            PokemonCardRepository.SetCards setCards = desiredSet == null || desiredSet.isBlank()
                    ? PokemonCardRepository.loadRandomSet(server, random)
                    : PokemonCardRepository.loadSet(server, desiredSet);

            int totalCards = profile.totalCards();
            for (PokemonPackOdds.SlotRule slot : profile.slots()) {
                for (int i = 0; i < slot.count(); i++) {
                    if (active != null && active.cancelled) return List.of();
                    ItemStack stack = buildSlot(server, setCards, slot, random);
                    if (stack.isEmpty()) {
                        throw new IllegalStateException("Pokemon pack slot produced an empty card: " + slot.name());
                    }
                    out.add(stack);
                    int percent = Math.min(99, (int) Math.round((out.size() * 100.0) / totalCards));
                    ModPayloads.sendUnpackProgress(player, percent);
                }
            }
            return List.copyOf(out);
        } catch (Exception ex) {
            throw new RuntimeException(ex);
        }
    }

    private static ItemStack buildSlot(MinecraftServer server, PokemonCardRepository.SetCards setCards,
                                       PokemonPackOdds.SlotRule slot, Random random) throws Exception {
        PokemonCardRepository.Card card = pickWeighted(setCards, slot, random);
        if (card == null) {
            card = PokemonCardRepository.pickFromAnySet(server, predicateFor(slot.fallback()), random);
        }
        if (card == null) return ItemStack.EMPTY;

        return PokemonCardStackBuilder.build(server, card, slot.foil());
    }

    private static PokemonCardRepository.Card pickWeighted(PokemonCardRepository.SetCards setCards,
                                                           PokemonPackOdds.SlotRule slot, Random random) {
        PokemonPackOdds.Category selected = select(slot.picks(), random);
        PokemonCardRepository.Card card = pick(setCards, predicateFor(selected), random);
        if (card != null) return card;

        card = pick(setCards, predicateFor(slot.fallback()), random);
        if (card != null) return card;

        for (PokemonPackOdds.WeightedPick pick : slot.picks()) {
            card = pick(setCards, predicateFor(pick.category()), random);
            if (card != null) return card;
        }
        return null;
    }

    private static PokemonPackOdds.Category select(List<PokemonPackOdds.WeightedPick> picks, Random random) {
        double total = 0.0D;
        for (PokemonPackOdds.WeightedPick pick : picks) {
            if (pick != null && pick.weight() > 0.0D) total += pick.weight();
        }
        if (total <= 0.0D) return PokemonPackOdds.Category.RARE_OR_BETTER;

        double roll = random.nextDouble() * total;
        double cursor = 0.0D;
        for (PokemonPackOdds.WeightedPick pick : picks) {
            if (pick == null || pick.weight() <= 0.0D) continue;
            cursor += pick.weight();
            if (roll < cursor) return pick.category();
        }
        return picks.getLast().category();
    }

    private static Predicate<PokemonCardRepository.Card> predicateFor(PokemonPackOdds.Category category) {
        return switch (category) {
            case COMMON -> PokemonPackGenerator::isCommonNonEnergy;
            case UNCOMMON -> PokemonPackGenerator::isUncommonNonEnergy;
            case PLAIN_RARE -> PokemonPackGenerator::isPlainRare;
            case REVERSE_BASE -> PokemonPackGenerator::isReverseBaseCandidate;
            case DOUBLE_RARE -> PokemonPackGenerator::isDoubleRare;
            case ULTRA_RARE -> PokemonPackGenerator::isUltraRare;
            case ILLUSTRATION_RARE -> PokemonPackGenerator::isIllustrationRare;
            case SPECIAL_ILLUSTRATION_RARE -> PokemonPackGenerator::isSpecialIllustrationRare;
            case HYPER_RARE -> PokemonPackGenerator::isHyperRare;
            case ACE_SPEC_RARE -> PokemonPackGenerator::isAceSpecRare;
            case SHINY_RARE -> PokemonPackGenerator::isShinyRare;
            case SHINY_ULTRA_RARE -> PokemonPackGenerator::isShinyUltraRare;
            case BLACK_WHITE_RARE -> PokemonPackGenerator::isBlackWhiteRare;
            case RARE_OR_BETTER -> PokemonPackGenerator::isRareOrBetter;
            case BASIC_ENERGY -> PokemonCardRepository.Card::isBasicEnergy;
        };
    }

    private static PokemonCardRepository.Card pick(PokemonCardRepository.SetCards setCards,
                                                   Predicate<PokemonCardRepository.Card> predicate, Random random) {
        return setCards == null ? null : setCards.pick(predicate, random);
    }

    private static boolean isCommonNonEnergy(PokemonCardRepository.Card card) {
        return card != null && card.isPokemonOrTrainer() && rarity(card).equals("common");
    }

    private static boolean isUncommonNonEnergy(PokemonCardRepository.Card card) {
        return card != null && card.isPokemonOrTrainer() && rarity(card).equals("uncommon");
    }

    private static boolean isReverseBaseCandidate(PokemonCardRepository.Card card) {
        return isCommonNonEnergy(card) || isUncommonNonEnergy(card) || isPlainRare(card);
    }

    private static boolean isPlainRare(PokemonCardRepository.Card card) {
        String rarity = rarity(card);
        return card != null && card.isPokemonOrTrainer()
                && rarity.contains("rare")
                && !isDoubleRare(card)
                && !isUltraRare(card)
                && !isIllustrationRare(card)
                && !isSpecialIllustrationRare(card)
                && !isHyperRare(card)
                && !isAceSpecRare(card)
                && !isShinyRare(card)
                && !isShinyUltraRare(card)
                && !isBlackWhiteRare(card);
    }

    private static boolean isRareOrBetter(PokemonCardRepository.Card card) {
        return card != null && card.isPokemonOrTrainer() && rarity(card).contains("rare");
    }

    private static boolean isDoubleRare(PokemonCardRepository.Card card) {
        return card != null && card.isPokemonOrTrainer() && rarity(card).equals("double rare");
    }

    private static boolean isUltraRare(PokemonCardRepository.Card card) {
        String rarity = rarity(card);
        return card != null && card.isPokemonOrTrainer()
                && (rarity.equals("ultra rare") || rarity.equals("rare ultra"));
    }

    private static boolean isIllustrationRare(PokemonCardRepository.Card card) {
        return card != null && card.isPokemonOrTrainer() && rarity(card).equals("illustration rare");
    }

    private static boolean isSpecialIllustrationRare(PokemonCardRepository.Card card) {
        return card != null && card.isPokemonOrTrainer() && rarity(card).equals("special illustration rare");
    }

    private static boolean isHyperRare(PokemonCardRepository.Card card) {
        String rarity = rarity(card);
        return card != null && card.isPokemonOrTrainer()
                && (rarity.equals("hyper rare") || rarity.equals("rare rainbow") || rarity.equals("rare secret"));
    }

    private static boolean isAceSpecRare(PokemonCardRepository.Card card) {
        return card != null && card.isPokemonOrTrainer() && rarity(card).equals("ace spec rare");
    }

    private static boolean isShinyRare(PokemonCardRepository.Card card) {
        return card != null && card.isPokemonOrTrainer() && rarity(card).equals("shiny rare");
    }

    private static boolean isShinyUltraRare(PokemonCardRepository.Card card) {
        return card != null && card.isPokemonOrTrainer() && rarity(card).equals("shiny ultra rare");
    }

    private static boolean isBlackWhiteRare(PokemonCardRepository.Card card) {
        return card != null && card.isPokemonOrTrainer() && rarity(card).equals("black white rare");
    }

    private static String rarity(PokemonCardRepository.Card card) {
        return card == null || card.rarity() == null ? "" : card.rarity().trim().toLowerCase(Locale.ROOT);
    }

    private static void finishPack(MinecraftServer server, ServerPlayer player, PackOpenManager.Active active,
                                   List<ItemStack> cards, Throwable error) {
        try {
            if (active != null && active.cancelled) {
                ModPayloads.clearUnpackProgress(player);
                PackOpenManager.finish(player);
                return;
            }

            if (error != null || cards == null || cards.size() != TOTAL_CARDS) {
                refundPack(player, active);
                ModPayloads.clearUnpackProgress(player);
                PackOpenManager.finish(player);
                Throwable cause = error == null ? null : unwrap(error);
                Pokemon_tcg_addon.LOGGER.warn("[PokemonTCGAddon] Pokemon pack opening failed for {}: {}",
                        player.getName().getString(),
                        cause == null ? "unknown error" : cause.toString());
                player.sendSystemMessage(Component.literal("Pokemon pack opening failed. The pack was refunded."), true);
                return;
            }

            ItemStack bundle = PokemonBundles.yellowBundleStack();
            List<ItemStackTemplate> templates = cards.stream()
                    .map(ItemStack::copy)
                    .filter(stack -> !stack.isEmpty())
                    .map(ItemStackTemplate::fromNonEmptyStack)
                    .toList();
            bundle.set(DataComponents.BUNDLE_CONTENTS, new BundleContents(templates));
            ItemEntity dropped = player.drop(bundle, true);
            if (dropped == null) {
                giveOrDrop(player, bundle);
            }

            ModPayloads.sendUnpackProgress(player, 100);
            PackOpenManager.finish(player);
        } catch (Throwable t) {
            refundPack(player, active);
            ModPayloads.clearUnpackProgress(player);
            PackOpenManager.finish(player);
            Pokemon_tcg_addon.LOGGER.warn("[PokemonTCGAddon] Pokemon pack finalization failed: {}", t.toString());
        }
    }

    private static void refundPack(ServerPlayer player, PackOpenManager.Active active) {
        if (active == null || active.refundPackOne == null || active.refundPackOne.isEmpty()) return;
        giveOrDrop(player, active.refundPackOne.copy());
    }

    private static void giveOrDrop(ServerPlayer player, ItemStack stack) {
        if (player == null || stack == null || stack.isEmpty()) return;
        ItemStack remaining = stack.copy();
        boolean added = player.getInventory().add(remaining);
        player.getInventory().setChanged();
        if (!remaining.isEmpty()) {
            player.drop(remaining, false);
        }
        player.inventoryMenu.broadcastChanges();
        player.containerMenu.broadcastChanges();
    }

    private static Throwable unwrap(Throwable error) {
        Throwable t = error;
        while (t.getCause() != null && (t instanceof RuntimeException || t instanceof java.util.concurrent.CompletionException)) {
            t = t.getCause();
        }
        return t;
    }

    private PokemonPackGenerator() {
    }
}
