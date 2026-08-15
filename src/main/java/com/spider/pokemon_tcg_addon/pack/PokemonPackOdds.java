package com.spider.pokemon_tcg_addon.pack;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.spider.pokemon_tcg_addon.Pokemon_tcg_addon;

import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class PokemonPackOdds {
    private static final String RESOURCE_PATH = "data/pokemon_tcg_addon/pack_odds.json";
    private static volatile OddsData cached;

    public enum Category {
        COMMON,
        UNCOMMON,
        PLAIN_RARE,
        REVERSE_BASE,
        DOUBLE_RARE,
        ULTRA_RARE,
        ILLUSTRATION_RARE,
        SPECIAL_ILLUSTRATION_RARE,
        HYPER_RARE,
        ACE_SPEC_RARE,
        SHINY_RARE,
        SHINY_ULTRA_RARE,
        BLACK_WHITE_RARE,
        RARE_OR_BETTER,
        BASIC_ENERGY
    }

    public record WeightedPick(Category category, double weight) {
    }

    public record SlotRule(String name, int count, boolean foil, Category fallback, List<WeightedPick> picks) {
        public SlotRule {
            count = Math.max(1, count);
            picks = picks == null || picks.isEmpty()
                    ? List.of(new WeightedPick(fallback, 1.0D))
                    : List.copyOf(picks);
        }
    }

    public record Profile(String name, String source, Map<Category, Double> rareSlotRates,
                          Map<Category, Double> reversePlusRates, Map<Category, Double> reverseBaseRates) {
        public Profile {
            name = name == null || name.isBlank() ? "Pokemon booster" : name;
            source = source == null ? "" : source;
            rareSlotRates = copyRates(rareSlotRates);
            reversePlusRates = copyRates(reversePlusRates);
            reverseBaseRates = copyRates(reverseBaseRates);
        }

        public int totalCards() {
            int count = 0;
            for (SlotRule rule : slots()) {
                count += rule.count();
            }
            return count;
        }

        public List<SlotRule> slots() {
            ArrayList<SlotRule> out = new ArrayList<>();
            out.add(fixed("common", 4, false, Category.COMMON));
            out.add(fixed("uncommon", 3, false, Category.UNCOMMON));
            out.add(weighted("reverse_foil", 1, true, Category.REVERSE_BASE,
                    fillRemainder(reverseBaseRates, Category.REVERSE_BASE)));
            out.add(weighted("reverse_foil_plus", 1, true, Category.REVERSE_BASE,
                    fillRemainder(reversePlusRates, Category.REVERSE_BASE)));
            out.add(weighted("rare_foil", 1, true, Category.PLAIN_RARE,
                    fillRemainder(rareSlotRates, Category.PLAIN_RARE)));
            out.add(fixed("basic_energy", 1, false, Category.BASIC_ENERGY));
            return List.copyOf(out);
        }
    }

    public static Profile profileForSet(String setCode) {
        OddsData data = data();
        String set = normalizeKey(setCode);
        if (!set.isBlank()) {
            Profile profile = data.setProfiles().get(set);
            if (profile != null) return profile;
        }
        return data.generic();
    }

    private static OddsData data() {
        OddsData loaded = cached;
        if (loaded != null) return loaded;

        synchronized (PokemonPackOdds.class) {
            loaded = cached;
            if (loaded != null) return loaded;

            try (InputStream in = PokemonPackOdds.class.getClassLoader().getResourceAsStream(RESOURCE_PATH)) {
                if (in == null) {
                    Pokemon_tcg_addon.LOGGER.warn("[PokemonTCGAddon] Missing {}; using built-in Pokemon pack odds", RESOURCE_PATH);
                    loaded = new OddsData(defaultGeneric(), Map.of());
                } else {
                    try (InputStreamReader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                        JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
                        Profile generic = parseProfile(root.getAsJsonObject("generic"), defaultGeneric());
                        loaded = new OddsData(generic, parseSetProfiles(root.getAsJsonObject("sets"), generic));
                    }
                }
            } catch (Exception ex) {
                Pokemon_tcg_addon.LOGGER.warn("[PokemonTCGAddon] Failed to load {}; using built-in Pokemon pack odds: {}",
                        RESOURCE_PATH, ex.toString());
                loaded = new OddsData(defaultGeneric(), Map.of());
            }

            cached = loaded;
            return loaded;
        }
    }

    private static Map<String, Profile> parseSetProfiles(JsonObject obj, Profile generic) {
        if (obj == null) return Map.of();

        LinkedHashMap<String, Profile> out = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
            if (entry == null || entry.getKey() == null || !entry.getValue().isJsonObject()) continue;
            String set = normalizeKey(entry.getKey());
            if (set.isBlank()) continue;
            out.put(set, parseProfile(entry.getValue().getAsJsonObject(), generic));
        }
        return Map.copyOf(out);
    }

    private static Profile parseProfile(JsonObject obj, Profile defaults) {
        if (obj == null) return defaults;

        String name = string(obj, "name", defaults.name());
        String source = string(obj, "source", defaults.source());
        Map<Category, Double> rareSlot = obj.has("rare_slot_rates")
                ? parseRates(obj.getAsJsonObject("rare_slot_rates"))
                : defaults.rareSlotRates();
        Map<Category, Double> reversePlus = obj.has("reverse_plus_rates")
                ? parseRates(obj.getAsJsonObject("reverse_plus_rates"))
                : defaults.reversePlusRates();
        Map<Category, Double> reverseBase = obj.has("reverse_base_rates")
                ? parseRates(obj.getAsJsonObject("reverse_base_rates"))
                : defaults.reverseBaseRates();
        return new Profile(name, source, rareSlot, reversePlus, reverseBase);
    }

    private static Map<Category, Double> parseRates(JsonObject obj) {
        if (obj == null) return Map.of();

        LinkedHashMap<Category, Double> out = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : obj.entrySet()) {
            if (entry == null || entry.getKey() == null || entry.getValue() == null) continue;
            Category category = parseCategory(entry.getKey());
            if (category == null) {
                Pokemon_tcg_addon.LOGGER.warn("[PokemonTCGAddon] Ignoring unknown Pokemon pack odds category '{}'", entry.getKey());
                continue;
            }
            if (!entry.getValue().isJsonPrimitive() || !entry.getValue().getAsJsonPrimitive().isNumber()) continue;
            double weight = entry.getValue().getAsDouble();
            if (weight > 0.0D) out.put(category, weight);
        }
        return copyRates(out);
    }

    private static Category parseCategory(String raw) {
        String key = normalizeKey(raw);
        if (key.isBlank()) return null;
        return switch (key) {
            case "common" -> Category.COMMON;
            case "uncommon" -> Category.UNCOMMON;
            case "plain_rare", "rare" -> Category.PLAIN_RARE;
            case "reverse_base", "reverse_foil_base" -> Category.REVERSE_BASE;
            case "double_rare" -> Category.DOUBLE_RARE;
            case "ultra_rare" -> Category.ULTRA_RARE;
            case "illustration_rare" -> Category.ILLUSTRATION_RARE;
            case "special_illustration_rare", "sir" -> Category.SPECIAL_ILLUSTRATION_RARE;
            case "hyper_rare", "gold_rare" -> Category.HYPER_RARE;
            case "ace_spec_rare", "ace_spec" -> Category.ACE_SPEC_RARE;
            case "shiny_rare" -> Category.SHINY_RARE;
            case "shiny_ultra_rare" -> Category.SHINY_ULTRA_RARE;
            case "black_white_rare", "bwr" -> Category.BLACK_WHITE_RARE;
            case "rare_or_better" -> Category.RARE_OR_BETTER;
            case "basic_energy" -> Category.BASIC_ENERGY;
            default -> null;
        };
    }

    private static SlotRule fixed(String name, int count, boolean foil, Category category) {
        return new SlotRule(name, count, foil, category, List.of(new WeightedPick(category, 1.0D)));
    }

    private static SlotRule weighted(String name, int count, boolean foil, Category fallback,
                                     Map<Category, Double> rates) {
        ArrayList<WeightedPick> picks = new ArrayList<>();
        for (Map.Entry<Category, Double> entry : rates.entrySet()) {
            if (entry.getKey() != null && entry.getValue() != null && entry.getValue() > 0.0D) {
                picks.add(new WeightedPick(entry.getKey(), entry.getValue()));
            }
        }
        if (picks.isEmpty()) picks.add(new WeightedPick(fallback, 1.0D));
        return new SlotRule(name, count, foil, fallback, picks);
    }

    private static Map<Category, Double> fillRemainder(Map<Category, Double> rates, Category remainder) {
        LinkedHashMap<Category, Double> out = new LinkedHashMap<>();
        if (rates != null) {
            for (Map.Entry<Category, Double> entry : rates.entrySet()) {
                if (entry.getKey() != null && entry.getValue() != null && entry.getValue() > 0.0D) {
                    out.put(entry.getKey(), entry.getValue());
                }
            }
        }

        double total = 0.0D;
        for (double weight : out.values()) total += weight;
        if (total < 100.0D) {
            out.merge(remainder, 100.0D - total, Double::sum);
        }
        if (out.isEmpty()) out.put(remainder, 1.0D);
        return out;
    }

    private static Profile defaultGeneric() {
        LinkedHashMap<Category, Double> rareSlot = new LinkedHashMap<>();
        rareSlot.put(Category.DOUBLE_RARE, 13.54D);
        rareSlot.put(Category.ULTRA_RARE, 6.48D);

        LinkedHashMap<Category, Double> reversePlus = new LinkedHashMap<>();
        reversePlus.put(Category.ILLUSTRATION_RARE, 7.52D);
        reversePlus.put(Category.SPECIAL_ILLUSTRATION_RARE, 3.01D);
        reversePlus.put(Category.HYPER_RARE, 1.85D);

        LinkedHashMap<Category, Double> reverseBase = new LinkedHashMap<>();
        reverseBase.put(Category.COMMON, 55.0D);
        reverseBase.put(Category.UNCOMMON, 30.0D);
        reverseBase.put(Category.PLAIN_RARE, 15.0D);

        return new Profile(
                "Generic Scarlet & Violet-era booster",
                "Built-in fallback odds",
                rareSlot,
                reversePlus,
                reverseBase
        );
    }

    private static Map<Category, Double> copyRates(Map<Category, Double> rates) {
        if (rates == null || rates.isEmpty()) return Map.of();

        LinkedHashMap<Category, Double> out = new LinkedHashMap<>();
        for (Map.Entry<Category, Double> entry : rates.entrySet()) {
            if (entry == null || entry.getKey() == null || entry.getValue() == null) continue;
            double value = entry.getValue();
            if (value > 0.0D) out.put(entry.getKey(), value);
        }
        return Map.copyOf(out);
    }

    private static String string(JsonObject obj, String key, String fallback) {
        if (obj == null || key == null || !obj.has(key) || obj.get(key).isJsonNull()) return fallback;
        String value = obj.get(key).getAsString();
        return value == null || value.isBlank() ? fallback : value.trim();
    }

    private static String normalizeKey(String value) {
        if (value == null) return "";
        return value.trim()
                .toLowerCase(Locale.ROOT)
                .replace('-', '_')
                .replace(' ', '_');
    }

    private record OddsData(Profile generic, Map<String, Profile> setProfiles) {
    }

    private PokemonPackOdds() {
    }
}
