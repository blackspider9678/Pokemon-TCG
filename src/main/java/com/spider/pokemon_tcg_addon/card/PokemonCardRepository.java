package com.spider.pokemon_tcg_addon.card;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.spider.pokemon_tcg_addon.Pokemon_tcg_addon;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Random;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;

public final class PokemonCardRepository {
    private static final String CONTENTS_URL =
            "https://api.github.com/repos/PokemonTCG/pokemon-tcg-data/contents/cards/en?ref=master";
    private static final String RAW_SET_URL =
            "https://raw.githubusercontent.com/PokemonTCG/pokemon-tcg-data/master/cards/en/%s.json";

    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private static final Gson GSON = new Gson();
    private static final Map<String, SetCards> MEMORY = new ConcurrentHashMap<>();
    private static final Map<String, Object> DOWNLOAD_LOCKS = new ConcurrentHashMap<>();

    public static SetCards loadSet(MinecraftServer server, String setCode) throws Exception {
        String set = sanitizeSetCode(setCode);
        if (set.isBlank()) return loadRandomSet(server, new Random());

        String key = root(server).toAbsolutePath() + "|" + set;
        SetCards cached = MEMORY.get(key);
        if (cached != null) return cached;

        Path file = cardsDir(server).resolve(set + ".json");
        if (!Files.exists(file)) {
            Object lock = DOWNLOAD_LOCKS.computeIfAbsent(file.toAbsolutePath().normalize().toString(), ignored -> new Object());
            synchronized (lock) {
                if (!Files.exists(file)) {
                    downloadToFile(String.format(Locale.ROOT, RAW_SET_URL, set), file);
                }
            }
        }

        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonArray array = JsonParser.parseReader(reader).getAsJsonArray();
            SetCards parsed = parseSet(set, array);
            MEMORY.put(key, parsed);
            return parsed;
        }
    }

    public static SetCards loadRandomSet(MinecraftServer server, Random random) throws Exception {
        List<String> sets = listSetCodes(server);
        if (sets.isEmpty()) throw new IllegalStateException("PokemonTCG set index is empty");

        Random r = random == null ? new Random() : random;
        Exception last = null;
        for (int i = 0; i < Math.min(16, sets.size()); i++) {
            String set = sets.get(r.nextInt(sets.size()));
            try {
                SetCards cards = loadSet(server, set);
                if (!cards.cards().isEmpty()) return cards;
            } catch (Exception ex) {
                last = ex;
            }
        }

        if (last != null) throw last;
        return loadSet(server, sets.getFirst());
    }

    public static Card pickFromAnySet(MinecraftServer server, Predicate<Card> predicate, Random random) throws Exception {
        List<String> sets = listSetCodes(server);
        if (sets.isEmpty()) return null;

        Random r = random == null ? new Random() : random;
        ArrayList<String> tried = new ArrayList<>();
        for (int i = 0; i < Math.min(24, sets.size()); i++) {
            String set = sets.get(r.nextInt(sets.size()));
            tried.add(set);
            SetCards cards = loadSet(server, set);
            Card picked = cards.pick(predicate, r);
            if (picked != null) return picked;
        }

        for (String set : sets) {
            if (tried.contains(set)) continue;
            SetCards cards = loadSet(server, set);
            Card picked = cards.pick(predicate, r);
            if (picked != null) return picked;
        }
        return null;
    }

    public static Card findBySetAndNumber(MinecraftServer server, String setCode, String collectorNumber) throws Exception {
        String set = sanitizeSetCode(setCode);
        String number = collectorNumber == null ? "" : collectorNumber.trim();
        if (set.isBlank() || number.isBlank()) return null;

        SetCards cards = loadSet(server, set);
        for (Card card : cards.cards()) {
            if (card == null) continue;
            if (card.number().equalsIgnoreCase(number) || card.id().equalsIgnoreCase(number)) {
                return card;
            }
        }
        return null;
    }

    public static SearchResult searchCards(MinecraftServer server, String query, int page, int pageSize) throws Exception {
        SearchSpec spec = SearchSpec.parse(query);
        int safePage = Math.max(1, page);
        int safePageSize = Math.max(1, Math.min(pageSize, 175));
        int offset = (safePage - 1) * safePageSize;

        List<String> sets = spec.setCode().isBlank() ? listSetCodes(server) : List.of(spec.setCode());
        ArrayList<Card> matches = new ArrayList<>();
        for (String set : sets) {
            SetCards cards = loadSet(server, set);
            for (Card card : cards.cards()) {
                if (spec.matches(card)) matches.add(card);
            }
        }

        matches.sort((a, b) -> {
            int byName = String.CASE_INSENSITIVE_ORDER.compare(a.name(), b.name());
            if (byName != 0) return byName;
            int bySet = String.CASE_INSENSITIVE_ORDER.compare(a.setCode(), b.setCode());
            if (bySet != 0) return bySet;
            return compareCollectorNumbers(a.number(), b.number());
        });

        int total = matches.size();
        int from = Math.min(offset, total);
        int to = Math.min(total, from + safePageSize);
        List<Card> pageCards = from >= to ? List.of() : List.copyOf(matches.subList(from, to));
        boolean hasMore = total > to;
        String canonical = pageCards.isEmpty() ? spec.nameQuery() : pageCards.getFirst().name();
        return new SearchResult(safePage, total, hasMore, canonical, pageCards);
    }

    public static List<String> listSetCodes(MinecraftServer server) throws Exception {
        Path index = root(server).resolve("set-index.json");
        if (Files.exists(index)) {
            try (Reader reader = Files.newBufferedReader(index, StandardCharsets.UTF_8)) {
                JsonArray arr = JsonParser.parseReader(reader).getAsJsonArray();
                ArrayList<String> out = new ArrayList<>();
                for (JsonElement el : arr) {
                    String value = el.getAsString();
                    if (!value.isBlank()) out.add(value);
                }
                if (!out.isEmpty()) return List.copyOf(out);
            }
        }

        HttpRequest request = HttpRequest.newBuilder(URI.create(CONTENTS_URL))
                .timeout(Duration.ofSeconds(20))
                .GET()
                .header("User-Agent", "pokemon-tcg-addon/1.0")
                .build();
        HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() / 100 != 2) {
            throw new IllegalStateException("PokemonTCG set index request failed: HTTP " + response.statusCode());
        }

        JsonArray array = JsonParser.parseString(response.body()).getAsJsonArray();
        ArrayList<String> sets = new ArrayList<>();
        for (JsonElement el : array) {
            JsonObject obj = el.getAsJsonObject();
            String name = string(obj, "name");
            if (!name.endsWith(".json")) continue;
            String set = sanitizeSetCode(name.substring(0, name.length() - ".json".length()));
            if (!set.isBlank()) sets.add(set);
        }
        sets.sort(Comparator.naturalOrder());

        Files.createDirectories(index.getParent());
        try (Writer writer = Files.newBufferedWriter(index, StandardCharsets.UTF_8)) {
            GSON.toJson(sets, writer);
        }
        return List.copyOf(sets);
    }

    private static void downloadToFile(String url, Path file) throws Exception {
        Files.createDirectories(file.getParent());
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(30))
                .GET()
                .header("User-Agent", "pokemon-tcg-addon/1.0")
                .build();
        HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() / 100 != 2) {
            throw new IllegalStateException("PokemonTCG data request failed: HTTP " + response.statusCode() + " for " + url);
        }

        Path tmp = file.resolveSibling(file.getFileName() + "." + UUID.randomUUID() + ".tmp");
        Files.writeString(tmp, response.body(), StandardCharsets.UTF_8);
        try {
            replaceWithRetry(tmp, file);
        } finally {
            try {
                Files.deleteIfExists(tmp);
            } catch (IOException ignored) {
            }
        }
    }

    private static void replaceWithRetry(Path tmp, Path file) throws IOException {
        IOException last = null;
        for (int attempt = 0; attempt < 6; attempt++) {
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
                return;
            } catch (IOException ex) {
                last = ex;
                if (Files.exists(file) && isReadableJsonArray(file)) {
                    return;
                }
                sleepQuietly(40L * (attempt + 1));
            }
        }
        if (last != null) throw last;
    }

    private static boolean isReadableJsonArray(Path file) {
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            return JsonParser.parseReader(reader).isJsonArray();
        } catch (Exception ignored) {
            return false;
        }
    }

    private static void sleepQuietly(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    private static SetCards parseSet(String setCode, JsonArray array) {
        ArrayList<Card> cards = new ArrayList<>();
        for (JsonElement el : array) {
            if (!el.isJsonObject()) continue;
            Card card = parseCard(setCode, el.getAsJsonObject());
            if (card != null) cards.add(card);
        }
        return new SetCards(setCode, List.copyOf(cards));
    }

    private static Card parseCard(String setCode, JsonObject obj) {
        String id = string(obj, "id");
        String name = string(obj, "name");
        String number = string(obj, "number");
        if (id.isBlank() || name.isBlank() || number.isBlank()) return null;

        String supertype = string(obj, "supertype");
        List<String> subtypes = strings(obj, "subtypes");
        List<String> types = strings(obj, "types");
        String rarity = string(obj, "rarity");
        String hp = string(obj, "hp");
        String evolvesFrom = string(obj, "evolvesFrom");
        List<String> evolvesTo = strings(obj, "evolvesTo");
        List<String> weaknesses = typedValues(obj, "weaknesses");
        List<String> resistances = typedValues(obj, "resistances");
        Map<String, String> legalities = legalities(obj);
        String imageUrl = imageUrl(obj);

        String typeLine = buildTypeLine(supertype, subtypes, types);
        String rulesText = buildRulesText(obj, hp, evolvesFrom, evolvesTo, weaknesses, resistances);
        return new Card(
                id,
                name,
                sanitizeSetCode(setCode),
                number,
                rarity,
                supertype,
                subtypes,
                types,
                hp,
                evolvesFrom,
                evolvesTo,
                weaknesses,
                resistances,
                legalities,
                typeLine,
                rulesText,
                imageUrl,
                Double.NaN
        );
    }

    private static String buildTypeLine(String supertype, List<String> subtypes, List<String> types) {
        ArrayList<String> parts = new ArrayList<>();
        if (!supertype.isBlank()) parts.add(supertype);
        parts.addAll(subtypes);
        parts.addAll(types);
        return String.join(" - ", parts);
    }

    private static String buildRulesText(JsonObject obj, String hp, String evolvesFrom, List<String> evolvesTo,
                                         List<String> weaknesses, List<String> resistances) {
        ArrayList<String> lines = new ArrayList<>();
        if (!hp.isBlank()) lines.add("HP: " + hp);
        if (!evolvesFrom.isBlank()) lines.add("Evolves from: " + evolvesFrom);
        if (evolvesTo != null && !evolvesTo.isEmpty()) lines.add("Evolves to: " + String.join(", ", evolvesTo));

        addAbilities(lines, obj.getAsJsonArray("abilities"));
        addAttacks(lines, obj.getAsJsonArray("attacks"));

        if (weaknesses != null && !weaknesses.isEmpty()) lines.add("Weakness: " + String.join(", ", weaknesses));
        if (resistances != null && !resistances.isEmpty()) lines.add("Resistance: " + String.join(", ", resistances));
        String flavor = string(obj, "flavorText");
        if (!flavor.isBlank()) lines.add(flavor);
        return String.join("\n", lines);
    }

    private static void addAbilities(List<String> lines, JsonArray abilities) {
        if (abilities == null) return;
        for (JsonElement el : abilities) {
            if (!el.isJsonObject()) continue;
            JsonObject ability = el.getAsJsonObject();
            String name = string(ability, "name");
            String type = string(ability, "type");
            String text = string(ability, "text");
            String title = name.isBlank() ? type : (type.isBlank() ? name : name + " (" + type + ")");
            if (!title.isBlank() || !text.isBlank()) lines.add(title + ": " + text);
        }
    }

    private static void addAttacks(List<String> lines, JsonArray attacks) {
        if (attacks == null) return;
        for (JsonElement el : attacks) {
            if (!el.isJsonObject()) continue;
            JsonObject attack = el.getAsJsonObject();
            String name = string(attack, "name");
            String damage = string(attack, "damage");
            String text = string(attack, "text");
            String cost = String.join("/", strings(attack, "cost"));
            ArrayList<String> bits = new ArrayList<>();
            if (!cost.isBlank()) bits.add(cost);
            if (!damage.isBlank()) bits.add(damage);
            String suffix = bits.isEmpty() ? "" : " [" + String.join(", ", bits) + "]";
            if (!name.isBlank() || !text.isBlank()) lines.add("Attack: " + name + suffix + ": " + text);
        }
    }

    private static List<String> typedValues(JsonObject obj, String key) {
        JsonArray arr = obj.getAsJsonArray(key);
        if (arr == null) return List.of();
        ArrayList<String> out = new ArrayList<>();
        for (JsonElement el : arr) {
            if (!el.isJsonObject()) continue;
            JsonObject value = el.getAsJsonObject();
            String type = string(value, "type");
            String amount = string(value, "value");
            if (!type.isBlank() && !amount.isBlank()) out.add(type + " " + amount);
            else if (!type.isBlank()) out.add(type);
        }
        return List.copyOf(out);
    }

    private static String imageUrl(JsonObject obj) {
        JsonObject images = obj.getAsJsonObject("images");
        if (images == null) return "";
        String large = string(images, "large");
        if (!large.isBlank()) return large;
        return string(images, "small");
    }

    private static Map<String, String> legalities(JsonObject obj) {
        JsonObject legalities = obj.getAsJsonObject("legalities");
        if (legalities == null) return Map.of();

        LinkedHashMap<String, String> out = new LinkedHashMap<>();
        for (Map.Entry<String, JsonElement> entry : legalities.entrySet()) {
            if (entry == null || entry.getKey() == null || entry.getKey().isBlank()) continue;
            JsonElement value = entry.getValue();
            if (value == null || value.isJsonNull()) continue;
            String status = value.getAsString();
            if (status == null || status.isBlank()) continue;
            out.put(
                    entry.getKey().trim().toLowerCase(Locale.ROOT),
                    status.trim().toLowerCase(Locale.ROOT).replace(' ', '_')
            );
        }
        return out.isEmpty() ? Map.of() : Map.copyOf(out);
    }

    private static List<String> strings(JsonObject obj, String key) {
        JsonArray arr = obj.getAsJsonArray(key);
        if (arr == null) return List.of();
        ArrayList<String> out = new ArrayList<>();
        for (JsonElement el : arr) {
            if (el == null || el.isJsonNull()) continue;
            String value = el.getAsString();
            if (!value.isBlank()) out.add(value);
        }
        return List.copyOf(out);
    }

    private static String string(JsonObject obj, String key) {
        if (obj == null || key == null || !obj.has(key) || obj.get(key).isJsonNull()) return "";
        return obj.get(key).getAsString().trim();
    }

    private static String sanitizeSetCode(String setCode) {
        String set = setCode == null ? "" : setCode.trim().toLowerCase(Locale.ROOT);
        if (!set.matches("[a-z0-9_\\-]+")) {
            set = set.replaceAll("[^a-z0-9_\\-]", "");
        }
        return set;
    }

    private static int compareCollectorNumbers(String left, String right) {
        int leftNumber = leadingNumber(left);
        int rightNumber = leadingNumber(right);
        if (leftNumber != rightNumber) return Integer.compare(leftNumber, rightNumber);
        return String.CASE_INSENSITIVE_ORDER.compare(left == null ? "" : left, right == null ? "" : right);
    }

    private static int leadingNumber(String value) {
        if (value == null) return Integer.MAX_VALUE;
        int i = 0;
        while (i < value.length() && Character.isDigit(value.charAt(i))) i++;
        if (i <= 0) return Integer.MAX_VALUE;
        try {
            return Integer.parseInt(value.substring(0, i));
        } catch (NumberFormatException ignored) {
            return Integer.MAX_VALUE;
        }
    }

    private static String normalizeSearchText(String value) {
        if (value == null) return "";
        String normalized = value.toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", " ")
                .replaceAll("\\s+", " ")
                .trim();
        return normalized;
    }

    private static Path root(MinecraftServer server) {
        Path dir = server.getWorldPath(LevelResource.ROOT)
                .resolve("mtgcard")
                .resolve(Pokemon_tcg_addon.GAME_ID);
        try {
            Files.createDirectories(dir);
        } catch (Exception ignored) {
        }
        return dir;
    }

    private static Path cardsDir(MinecraftServer server) {
        Path dir = root(server).resolve("cards").resolve("en");
        try {
            Files.createDirectories(dir);
        } catch (Exception ignored) {
        }
        return dir;
    }

    public record SetCards(String setCode, List<Card> cards) {
        public Card pick(Predicate<Card> predicate, Random random) {
            Objects.requireNonNull(predicate, "predicate");
            ArrayList<Card> candidates = new ArrayList<>();
            for (Card card : cards) {
                if (predicate.test(card)) candidates.add(card);
            }
            if (candidates.isEmpty()) return null;
            Random r = random == null ? new Random() : random;
            return candidates.get(r.nextInt(candidates.size()));
        }
    }

    public record SearchResult(int page, int total, boolean hasMore, String canonicalName, List<Card> cards) {
        public SearchResult {
            page = Math.max(1, page);
            total = Math.max(0, total);
            canonicalName = canonicalName == null ? "" : canonicalName;
            cards = cards == null || cards.isEmpty() ? List.of() : List.copyOf(cards);
        }
    }

    private record SearchSpec(String setCode, String nameQuery, List<String> tokens) {
        static SearchSpec parse(String query) {
            String raw = query == null ? "" : query.trim();
            String set = "";
            ArrayList<String> parts = new ArrayList<>();
            if (!raw.isBlank()) {
                for (String token : raw.split("\\s+")) {
                    if (token == null || token.isBlank()) continue;
                    String lower = token.toLowerCase(Locale.ROOT);
                    if (lower.startsWith("set:") || lower.startsWith("s:")) {
                        int idx = token.indexOf(':');
                        set = sanitizeSetCode(token.substring(idx + 1));
                        continue;
                    }
                    parts.add(token.replace("\"", ""));
                }
            }

            String name = String.join(" ", parts).trim();
            String normalized = normalizeSearchText(name);
            List<String> tokens = normalized.isBlank() ? List.of() : List.of(normalized.split("\\s+"));
            return new SearchSpec(set, name, tokens);
        }

        boolean matches(Card card) {
            if (card == null) return false;
            if (!setCode.isBlank() && !card.setCode().equalsIgnoreCase(setCode)) return false;
            if (tokens.isEmpty()) return true;

            String haystack = normalizeSearchText(String.join(" ",
                    card.name(),
                    card.typeLine(),
                    card.rarity(),
                    card.supertype(),
                    String.join(" ", card.types()),
                    String.join(" ", card.subtypes())
            ));
            for (String token : tokens) {
                if (token == null || token.isBlank()) continue;
                if (!haystack.contains(token)) return false;
            }
            return true;
        }
    }

    public record Card(
            String id,
            String name,
            String setCode,
            String number,
            String rarity,
            String supertype,
            List<String> subtypes,
            List<String> types,
            String hp,
            String evolvesFrom,
            List<String> evolvesTo,
            List<String> weaknesses,
            List<String> resistances,
            Map<String, String> legalities,
            String typeLine,
            String rulesText,
            String imageUrl,
            double priceUsd
    ) {
        public boolean isBasicEnergy() {
            return "energy".equalsIgnoreCase(supertype)
                    && (subtypes.stream().anyMatch(s -> s.equalsIgnoreCase("basic"))
                    || name.toLowerCase(Locale.ROOT).endsWith(" energy"));
        }

        public boolean isEnergy() {
            return "energy".equalsIgnoreCase(supertype);
        }

        public boolean isPokemonOrTrainer() {
            return !isEnergy();
        }
    }

    private PokemonCardRepository() {
    }
}
