package com.spider.pokemon_tcg_addon.card;

import com.spider.mtgcard.util.CardStackBuilders;
import com.spider.pokemon_tcg_addon.Pokemon_tcg_addon;
import com.spider.pokemon_tcg_addon.item.PokemonItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

public final class PokemonCardStackBuilder {
    public static ItemStack build(PokemonCardRepository.Card card, boolean foilVisual) {
        return build(null, card, foilVisual);
    }

    public static ItemStack build(MinecraftServer server, PokemonCardRepository.Card card, boolean foilVisual) {
        if (card == null || card.id().isBlank()) return ItemStack.EMPTY;

        PokemonCardPrices.PriceData price = PokemonCardPrices.resolve(server, card);
        String instanceUid = UUID.randomUUID().toString();
        ItemStack stack = new ItemStack(PokemonItems.POKEMON_CARD, 1);
        CompoundTag root = new CompoundTag();

        CompoundTag tcg = new CompoundTag();
        putCardMeta(tcg, card, price, foilVisual);
        tcg.putString("game", Pokemon_tcg_addon.GAME_ID);
        putInstanceUid(tcg, instanceUid);
        tcg.putString("supertype", card.supertype());
        putList(tcg, "subtypes", card.subtypes());
        putList(tcg, "pokemon_types", card.types());
        putList(tcg, "weaknesses", card.weaknesses());
        putList(tcg, "resistances", card.resistances());
        putIfNotBlank(tcg, "hp", card.hp());
        putIfNotBlank(tcg, "evolves_from", card.evolvesFrom());
        putList(tcg, "evolves_to", card.evolvesTo());

        CompoundTag mtg = new CompoundTag();
        putCardMeta(mtg, card, price, foilVisual);
        mtg.putString("game", Pokemon_tcg_addon.GAME_ID);
        putInstanceUid(mtg, instanceUid);
        putPokemonHealthCounter(mtg, card);

        root.put("tcg_meta", tcg);
        root.put("mtg_meta", mtg);
        putInstanceUid(root, instanceUid);

        CompoundTag flags = new CompoundTag();
        flags.putBoolean("foil", foilVisual);
        root.put("tcg_flags", flags);
        root.putBoolean("tcg_foil", foilVisual);
        root.putBoolean("mtg_foil", foilVisual);

        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(root));
        CardStackBuilders.applyColoredNameIfUnset(stack, card.name(), displayRarity(card.rarity()));

        if (foilVisual) {
            stack.set(DataComponents.ENCHANTMENT_GLINT_OVERRIDE, true);
        }
        return stack;
    }

    private static void putCardMeta(CompoundTag meta, PokemonCardRepository.Card card,
                                    PokemonCardPrices.PriceData price, boolean foilVisual) {
        meta.putString("id", card.id());
        meta.putString("name", card.name());
        meta.putString("set", card.setCode());
        meta.putString("collector_number", card.number());
        putIfNotBlank(meta, "rarity", card.rarity());
        putIfNotBlank(meta, "type_line", card.typeLine());
        putIfNotBlank(meta, "oracle_text", card.rulesText());
        putIfNotBlank(meta, "image_png", card.imageUrl());
        meta.putString("layout", "pokemon");
        putMap(meta, "legalities", card.legalities());

        putPriceMeta(meta, card, price, foilVisual);
    }

    private static void putPriceMeta(CompoundTag meta, PokemonCardRepository.Card card,
                                     PokemonCardPrices.PriceData price, boolean foilVisual) {
        long priceItems = PokemonCardPrices.currencyItems(price, card, foilVisual);
        meta.putInt("price_items", (int) Math.min(Integer.MAX_VALUE, priceItems));

        CompoundTag prices = new CompoundTag();
        if (price != null && price.hasLivePrice()) {
            meta.putString("price_source", price.source().isBlank() ? "pokemon_tcg_api" : price.source());
            putIfNotBlank(meta, "price_updated_at", price.updatedAt());

            double selectedUsd = price.chosenUsdValue(foilVisual);
            if (!Double.isNaN(selectedUsd)) {
                meta.putDouble("price_usd", selectedUsd);
            }

            putIfNotBlank(prices, "usd", price.usd());
            putIfNotBlank(prices, "usd_foil", price.usdFoil());
            putIfNotBlank(prices, "usdFoil", price.usdFoil());
            putIfNotBlank(prices, "eur", price.eur());
            putIfNotBlank(prices, "eur_foil", price.eurFoil());
            putIfNotBlank(prices, "eurFoil", price.eurFoil());
        } else {
            int fallback = PokemonCardPrices.diamonds(card);
            meta.putString("price_source", "pokemon_rarity_fallback");
            meta.putDouble("price_usd", fallback);
            prices.putDouble("usd", fallback);
        }
        if (!prices.isEmpty()) meta.put("prices", prices);
    }

    private static void putInstanceUid(CompoundTag tag, String instanceUid) {
        if (tag == null || instanceUid == null || instanceUid.isBlank()) return;
        tag.putString("mtg_uid", instanceUid);
        tag.putString("tcg_uid", instanceUid);
    }

    private static void putIfNotBlank(CompoundTag tag, String key, String value) {
        if (value != null && !value.isBlank()) tag.putString(key, value);
    }

    private static void putList(CompoundTag tag, String key, List<String> values) {
        if (values == null || values.isEmpty()) return;
        ListTag list = new ListTag();
        for (String value : values) {
            if (value == null || value.isBlank()) continue;
            list.add(StringTag.valueOf(value));
        }
        if (!list.isEmpty()) tag.put(key, list);
    }

    private static void putMap(CompoundTag tag, String key, Map<String, String> values) {
        if (values == null || values.isEmpty()) return;
        CompoundTag out = new CompoundTag();
        for (Map.Entry<String, String> entry : values.entrySet()) {
            if (entry == null || entry.getKey() == null || entry.getValue() == null) continue;
            String name = entry.getKey().trim();
            String value = entry.getValue().trim();
            if (name.isBlank() || value.isBlank()) continue;
            out.putString(name, value);
        }
        if (!out.isEmpty()) tag.put(key, out);
    }

    private static void putPokemonHealthCounter(CompoundTag meta, PokemonCardRepository.Card card) {
        if (!isPokemon(card)) return;

        int hp = parseHp(card.hp());
        if (hp <= 0) return;

        CompoundTag counters = meta.getCompound("counters").orElseGet(CompoundTag::new);
        counters.putInt("health", hp);
        meta.put("counters", counters);

        CompoundTag names = meta.getCompound("counter_names").orElseGet(CompoundTag::new);
        names.putString("health", "Health");
        meta.put("counter_names", names);

        CompoundTag icons = meta.getCompound("counter_icons").orElseGet(CompoundTag::new);
        icons.putString("health", "flatstamped_heart");
        meta.put("counter_icons", icons);
    }

    private static boolean isPokemon(PokemonCardRepository.Card card) {
        String supertype = card.supertype() == null ? "" : card.supertype();
        String normalized = Normalizer.normalize(supertype, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .trim()
                .toLowerCase(Locale.ROOT);
        return normalized.equals("pokemon");
    }

    private static int parseHp(String hp) {
        if (hp == null || hp.isBlank()) return 0;

        StringBuilder digits = new StringBuilder();
        for (int i = 0; i < hp.length(); i++) {
            char c = hp.charAt(i);
            if (Character.isDigit(c)) {
                digits.append(c);
            } else if (digits.length() > 0) {
                break;
            }
        }
        if (digits.length() == 0) return 0;

        try {
            return Integer.parseInt(digits.toString());
        } catch (NumberFormatException ignored) {
            return 0;
        }
    }

    private static String displayRarity(String rarity) {
        String value = rarity == null ? "" : rarity.trim().toLowerCase(Locale.ROOT);
        if (value.equals("common")) return "common";
        if (value.equals("uncommon")) return "uncommon";
        if (value.contains("rare")) return "rare";
        return value;
    }

    private PokemonCardStackBuilder() {
    }
}
