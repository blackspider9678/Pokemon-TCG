package com.spider.pokemon_tcg_addon.card;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.spider.mtgcard.config.MtgcardConfig;
import com.spider.pokemon_tcg_addon.Pokemon_tcg_addon;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.Normalizer;
import java.time.Duration;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class PokemonCardPrices {
    private static final String PRICE_SEARCH_URL =
            "https://api.pokemontcg.io/v2/cards?q=%s&pageSize=1&select=id,tcgplayer,cardmarket";
    private static final Duration CACHE_TTL = Duration.ofHours(12);
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private static final Gson GSON = new Gson();
    private static final Map<String, CachedPrice> MEMORY = new ConcurrentHashMap<>();
    private static final Map<String, Object> PRICE_LOCKS = new ConcurrentHashMap<>();

    public record PriceData(
            String usd,
            String usdFoil,
            String eur,
            String eurFoil,
            String source,
            String updatedAt
    ) {
        public boolean hasLivePrice() {
            return isValidPrice(usd)
                    || isValidPrice(usdFoil)
                    || isValidPrice(eur)
                    || isValidPrice(eurFoil);
        }

        public String chosenUsd(boolean preferFoil) {
            return pickBest(preferFoil, usd, usdFoil);
        }

        public double chosenUsdValue(boolean preferFoil) {
            return parsePriceOrNaN(chosenUsd(preferFoil));
        }
    }

    private record CachedPrice(PriceData price, long cachedAt) {
        boolean fresh() {
            return cachedAt > 0L && System.currentTimeMillis() - cachedAt <= CACHE_TTL.toMillis();
        }
    }

    public static PriceData resolve(MinecraftServer server, PokemonCardRepository.Card card) {
        if (server == null || card == null || card.id() == null || card.id().isBlank()) return emptyPrice();

        String id = card.id().trim().toLowerCase(Locale.ROOT);
        Path file = pricesDir(server).resolve(sanitizeFileName(id) + ".json");
        String key = file.toAbsolutePath().normalize().toString();

        CachedPrice memory = MEMORY.get(key);
        if (memory != null && memory.fresh()) return memory.price();

        CachedPrice disk = readCache(file);
        if (disk != null && disk.fresh()) {
            MEMORY.put(key, disk);
            return disk.price();
        }

        Object lock = PRICE_LOCKS.computeIfAbsent(key, ignored -> new Object());
        synchronized (lock) {
            memory = MEMORY.get(key);
            if (memory != null && memory.fresh()) return memory.price();

            disk = readCache(file);
            if (disk != null && disk.fresh()) {
                MEMORY.put(key, disk);
                return disk.price();
            }

            try {
                PriceData fetched = fetchPrice(id);
                CachedPrice cached = new CachedPrice(fetched, System.currentTimeMillis());
                writeCache(file, id, cached);
                MEMORY.put(key, cached);
                return fetched;
            } catch (Exception ex) {
                if (disk != null && disk.price().hasLivePrice()) {
                    MEMORY.put(key, disk);
                    return disk.price();
                }
                Pokemon_tcg_addon.LOGGER.warn("Pokemon price lookup failed for {}: {}", id, ex.toString());
                return emptyPrice();
            }
        }
    }

    public static long currencyItems(MinecraftServer server, PokemonCardRepository.Card card, boolean preferFoil) {
        return currencyItems(resolve(server, card), card, preferFoil);
    }

    public static long currencyItems(PriceData price, PokemonCardRepository.Card card, boolean preferFoil) {
        long live = currencyItemsFromLivePrice(price, preferFoil);
        return live > 0L ? live : diamonds(card);
    }

    public static int diamonds(PokemonCardRepository.Card card) {
        return card == null ? 1 : diamonds(card.rarity());
    }

    public static int diamonds(String rarity) {
        String value = normalize(rarity);
        if (value.isBlank() || value.equals("common")) return 1;
        if (value.equals("uncommon")) return 2;
        if (value.equals("rare") || value.equals("black white rare") || value.equals("promo")) return 3;

        if (isGolden(value)) return 50;

        return switch (value) {
            case "rare holo",
                 "trainer gallery rare holo",
                 "rare prime",
                 "rare prism star",
                 "classic collection" -> 4;
            case "double rare",
                 "rare holo ex",
                 "rare holo gx",
                 "rare holo lv x",
                 "rare holo star",
                 "rare holo v",
                 "rare holo vmax",
                 "rare holo vstar",
                 "rare break",
                 "rare ace",
                 "ace spec rare",
                 "amazing rare",
                 "radiant rare",
                 "legend" -> 5;
            case "illustration rare",
                 "rare ultra",
                 "ultra rare",
                 "mega attack rare",
                 "rare shining",
                 "rare shiny",
                 "rare shiny gx",
                 "shiny rare",
                 "shiny ultra rare" -> 6;
            case "special illustration rare",
                 "rare rainbow",
                 "rare secret" -> 7;
            default -> value.contains("rare") ? 3 : 1;
        };
    }

    private static PriceData fetchPrice(String cardId) throws Exception {
        String query = URLEncoder.encode("id:" + cardId, StandardCharsets.UTF_8);
        HttpRequest request = HttpRequest.newBuilder(URI.create(String.format(Locale.ROOT, PRICE_SEARCH_URL, query)))
                .timeout(Duration.ofSeconds(20))
                .GET()
                .header("User-Agent", "pokemon-tcg-addon/1.0")
                .build();
        HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
        if (response.statusCode() / 100 != 2) {
            throw new IllegalStateException("HTTP " + response.statusCode());
        }

        JsonObject root = JsonParser.parseString(response.body()).getAsJsonObject();
        if (!root.has("data") || !root.get("data").isJsonArray() || root.getAsJsonArray("data").isEmpty()) {
            return emptyPrice();
        }
        JsonElement first = root.getAsJsonArray("data").get(0);
        if (first == null || !first.isJsonObject()) return emptyPrice();
        return parseApiCard(first.getAsJsonObject());
    }

    private static PriceData parseApiCard(JsonObject card) {
        JsonObject tcgplayer = card.getAsJsonObject("tcgplayer");
        JsonObject cardmarket = card.getAsJsonObject("cardmarket");

        String tcgUpdated = string(tcgplayer, "updatedAt");
        String marketUpdated = string(cardmarket, "updatedAt");

        JsonObject tcgPrices = tcgplayer == null ? null : tcgplayer.getAsJsonObject("prices");
        JsonObject marketPrices = cardmarket == null ? null : cardmarket.getAsJsonObject("prices");

        String usd = pickTcgVariant(tcgPrices, "normal", "holofoil", "reverseHolofoil",
                "1stEditionNormal", "1stEditionHolofoil");
        String usdFoil = pickTcgVariant(tcgPrices, "holofoil", "reverseHolofoil",
                "1stEditionHolofoil", "normal", "1stEditionNormal");
        String eur = pickNumber(marketPrices, "trendPrice", "averageSellPrice", "avg30", "avg7", "avg1",
                "lowPrice", "lowPriceExPlus");
        String eurFoil = pickNumber(marketPrices, "reverseHoloTrend", "reverseHoloAvg30", "reverseHoloAvg7",
                "reverseHoloAvg1", "reverseHoloSell", "reverseHoloLow", "trendPrice", "averageSellPrice");

        String source = isValidPrice(usd) || isValidPrice(usdFoil)
                ? "pokemon_tcg_api_tcgplayer"
                : (isValidPrice(eur) || isValidPrice(eurFoil) ? "pokemon_tcg_api_cardmarket" : "");
        String updated = !tcgUpdated.isBlank() ? tcgUpdated : marketUpdated;
        return new PriceData(usd, usdFoil, eur, eurFoil, source, updated);
    }

    private static String pickTcgVariant(JsonObject prices, String... variants) {
        if (prices == null) return "";
        for (String variant : variants) {
            JsonObject obj = prices.getAsJsonObject(variant);
            String picked = pickNumber(obj, "market", "mid", "low", "directLow", "high");
            if (isValidPrice(picked)) return picked;
        }
        return "";
    }

    private static String pickNumber(JsonObject obj, String... keys) {
        if (obj == null) return "";
        for (String key : keys) {
            if (key == null || key.isBlank() || !obj.has(key) || obj.get(key).isJsonNull()) continue;
            try {
                double value = obj.get(key).getAsDouble();
                if (value <= 0.0 || Double.isNaN(value) || Double.isInfinite(value)) continue;
                return BigDecimal.valueOf(value).stripTrailingZeros().toPlainString();
            } catch (Exception ignored) {
            }
        }
        return "";
    }

    private static long currencyItemsFromLivePrice(PriceData price, boolean preferFoil) {
        if (price == null || !price.hasLivePrice()) return 0L;

        String basis = MtgcardConfig.get().Price_Basis;
        String normalized = basis == null ? "USD" : basis.trim().toUpperCase(Locale.ROOT);
        String picked;
        if ("EUR".equals(normalized)) {
            picked = pickBest(preferFoil, price.eur(), price.eurFoil());
            if (!isValidPrice(picked)) picked = pickBest(preferFoil, price.usd(), price.usdFoil());
        } else {
            picked = pickBest(preferFoil, price.usd(), price.usdFoil());
            if (!isValidPrice(picked)) picked = pickBest(preferFoil, price.eur(), price.eurFoil());
        }

        long rounded = roundPriceToWhole(picked);
        return rounded <= 0L ? 0L : rounded;
    }

    private static String pickBest(boolean preferFoil, String normal, String foil) {
        if (preferFoil && isValidPrice(foil)) return foil.trim();
        if (isValidPrice(normal)) return normal.trim();
        if (isValidPrice(foil)) return foil.trim();
        return "";
    }

    private static long roundPriceToWhole(String price) {
        double value = parsePriceOrNaN(price);
        if (Double.isNaN(value) || value <= 0.0) return 0L;
        long rounded = Math.round(value);
        return Math.max(1L, rounded);
    }

    private static double parsePriceOrNaN(String price) {
        if (!isValidPrice(price)) return Double.NaN;
        try {
            double value = Double.parseDouble(price.trim());
            return value > 0.0 && !Double.isNaN(value) && !Double.isInfinite(value) ? value : Double.NaN;
        } catch (NumberFormatException ignored) {
            return Double.NaN;
        }
    }

    private static boolean isValidPrice(String price) {
        if (price == null) return false;
        String value = price.trim();
        return !value.isBlank() && !value.equals("-") && !value.equalsIgnoreCase("null");
    }

    private static CachedPrice readCache(Path file) {
        if (file == null || !Files.exists(file)) return null;
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            JsonObject obj = JsonParser.parseReader(reader).getAsJsonObject();
            long cachedAt = obj.has("cachedAt") && !obj.get("cachedAt").isJsonNull()
                    ? obj.get("cachedAt").getAsLong()
                    : 0L;
            PriceData price = new PriceData(
                    string(obj, "usd"),
                    string(obj, "usdFoil"),
                    string(obj, "eur"),
                    string(obj, "eurFoil"),
                    string(obj, "source"),
                    string(obj, "updatedAt")
            );
            return new CachedPrice(price, cachedAt);
        } catch (Exception ignored) {
            return null;
        }
    }

    private static void writeCache(Path file, String cardId, CachedPrice cached) throws IOException {
        if (file == null || cached == null || cached.price() == null) return;
        Files.createDirectories(file.getParent());

        JsonObject obj = new JsonObject();
        obj.addProperty("id", cardId);
        obj.addProperty("cachedAt", cached.cachedAt());
        obj.addProperty("usd", cached.price().usd());
        obj.addProperty("usdFoil", cached.price().usdFoil());
        obj.addProperty("eur", cached.price().eur());
        obj.addProperty("eurFoil", cached.price().eurFoil());
        obj.addProperty("source", cached.price().source());
        obj.addProperty("updatedAt", cached.price().updatedAt());

        Path tmp = file.resolveSibling(file.getFileName() + "." + UUID.randomUUID() + ".tmp");
        try (Writer writer = Files.newBufferedWriter(tmp, StandardCharsets.UTF_8)) {
            GSON.toJson(obj, writer);
        }
        try {
            Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(tmp);
        }
    }

    private static String string(JsonObject obj, String key) {
        if (obj == null || key == null || !obj.has(key) || obj.get(key).isJsonNull()) return "";
        return obj.get(key).getAsString().trim();
    }

    private static Path pricesDir(MinecraftServer server) {
        Path dir = server.getWorldPath(LevelResource.ROOT)
                .resolve("mtgcard")
                .resolve(Pokemon_tcg_addon.GAME_ID)
                .resolve("prices");
        try {
            Files.createDirectories(dir);
        } catch (Exception ignored) {
        }
        return dir;
    }

    private static String sanitizeFileName(String value) {
        String out = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        out = out.replaceAll("[^a-z0-9._\\-]+", "_");
        return out.isBlank() ? "unknown" : out;
    }

    private static PriceData emptyPrice() {
        return new PriceData("", "", "", "", "", "");
    }

    private static boolean isGolden(String value) {
        return value.contains("gold")
                || value.contains("golden")
                || value.equals("hyper rare")
                || value.equals("mega hyper rare");
    }

    private static String normalize(String rarity) {
        if (rarity == null) return "";
        return Normalizer.normalize(rarity, Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .replace('_', ' ')
                .replaceAll("[^a-zA-Z0-9 ]+", " ")
                .replaceAll("\\s+", " ")
                .trim()
                .toLowerCase(Locale.ROOT);
    }

    private PokemonCardPrices() {
    }
}
