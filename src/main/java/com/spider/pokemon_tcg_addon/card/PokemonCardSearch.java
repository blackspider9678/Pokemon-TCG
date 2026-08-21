package com.spider.pokemon_tcg_addon.card;

import com.spider.mtgcard.util.StackData;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Scryfall-style search using Pokemon TCG terminology. */
public final class PokemonCardSearch {
    public static boolean matches(PokemonCardRepository.Card card, String query) {
        return card != null && matches(new CardView(card), query);
    }

    public static boolean matches(ItemStack stack, String query) {
        if (stack == null || stack.isEmpty()) return false;
        CompoundTag meta = StackData.readCustom(stack).getCompound("tcg_meta").orElseGet(CompoundTag::new);
        return matches(new StackView(meta), query);
    }

    private static boolean matches(View card, String query) {
        List<String> tokens = lex(query);
        boolean group = true;
        boolean any = false;
        for (String token : tokens) {
            if (token.equalsIgnoreCase("or") || token.equals("|")) {
                any |= group;
                group = true;
            } else if (!token.equalsIgnoreCase("and")) {
                boolean negated = token.startsWith("-") && token.length() > 1;
                String term = negated ? token.substring(1) : token;
                boolean hit = matchTerm(card, term);
                group &= negated ? !hit : hit;
            }
        }
        return any || group;
    }

    private static boolean matchTerm(View c, String token) {
        Operator op = Operator.find(token);
        if (op == null) return contains(allText(c), token);
        String field = alias(token.substring(0, op.index));
        String value = token.substring(op.index + op.symbol.length()).trim();
        if (value.isBlank()) return true;
        return switch (field) {
            case "name" -> text(c.name(), value, op.symbol, true);
            case "set" -> text(c.set(), value, op.symbol, true);
            case "number", "id" -> text(c.number(), value, op.symbol, true);
            case "rarity" -> text(c.rarity(), value, op.symbol, false);
            case "category" -> text(c.supertype(), value, op.symbol, false);
            case "stage" -> text(c.subtypes(), value, op.symbol, false);
            case "type" -> text(c.types(), value, op.symbol, false);
            case "text" -> text(c.rules(), value, op.symbol, false);
            case "evolves" -> text(c.evolves(), value, op.symbol, false);
            case "weakness" -> text(c.weaknesses(), value, op.symbol, false);
            case "resistance" -> text(c.resistances(), value, op.symbol, false);
            case "hp" -> number(c.hp(), value, op.symbol);
            case "is" -> isFlag(c, value);
            default -> false;
        };
    }

    private static String alias(String field) {
        return switch (key(field)) {
            case "n" -> "name"; case "s", "edition" -> "set";
            case "cn", "collector", "collector_number" -> "number";
            case "r", "rar" -> "rarity";
            case "supertype", "cardtype", "card_type", "c" -> "category";
            case "subtype", "subtypes" -> "stage";
            case "types", "energy", "color", "colour" -> "type";
            case "o", "oracle", "rules" -> "text";
            case "evolvesfrom", "evolves_from", "evolution" -> "evolves";
            case "weak", "weaknesses" -> "weakness";
            case "resist", "resistances" -> "resistance";
            default -> key(field);
        };
    }

    private static boolean isFlag(View c, String raw) {
        String flag = key(raw);
        return switch (flag) {
            case "pokemon", "pokémon" -> contains(c.supertype(), "pokemon");
            case "trainer" -> contains(c.supertype(), "trainer");
            case "energy" -> contains(c.supertype(), "energy");
            case "basic" -> contains(c.subtypes(), "basic");
            case "special" -> contains(c.subtypes(), "special");
            default -> contains(allText(c), flag);
        };
    }

    private static boolean text(String actual, String expected, String op, boolean exactCapable) {
        if ("!=".equals(op)) return !key(actual).equals(key(expected));
        if ("=".equals(op) && exactCapable) return key(actual).equals(key(expected));
        return contains(actual, expected);
    }

    private static boolean number(String actual, String expected, String op) {
        try {
            double a = Double.parseDouble(actual.replaceAll("[^0-9.]", ""));
            double b = Double.parseDouble(expected);
            return switch (op) { case ">" -> a > b; case ">=" -> a >= b; case "<" -> a < b; case "<=" -> a <= b; case "!=" -> a != b; default -> a == b; };
        } catch (Exception ignored) { return false; }
    }

    private static String allText(View c) { return String.join(" ", c.name(), c.set(), c.number(), c.rarity(), c.supertype(), c.subtypes(), c.types(), c.rules(), c.evolves(), c.weaknesses(), c.resistances()); }
    private static boolean contains(String a, String b) { return key(a).contains(key(b)); }
    private static String key(String s) { return s == null ? "" : s.toLowerCase(Locale.ROOT).replace('é', 'e').trim(); }

    private static List<String> lex(String raw) {
        ArrayList<String> out = new ArrayList<>(); StringBuilder token = new StringBuilder(); char quote = 0;
        for (char ch : (raw == null ? "" : raw).toCharArray()) {
            if ((ch == '\"' || ch == '\'') ) { quote = quote == 0 ? ch : (quote == ch ? 0 : quote); continue; }
            if (Character.isWhitespace(ch) && quote == 0) { if (!token.isEmpty()) { out.add(token.toString()); token.setLength(0); } }
            else token.append(ch);
        }
        if (!token.isEmpty()) out.add(token.toString()); return out;
    }

    private record Operator(int index, String symbol) {
        static Operator find(String token) { for (String op : List.of("!=", ">=", "<=", ":", "=", ">", "<")) { int i = token.indexOf(op); if (i > 0) return new Operator(i, op); } return null; }
    }
    private interface View { String name(); String set(); String number(); String rarity(); String supertype(); String subtypes(); String types(); String hp(); String rules(); String evolves(); String weaknesses(); String resistances(); }
    private record CardView(PokemonCardRepository.Card card) implements View {
        public String name(){return card.name();} public String set(){return card.setCode();} public String number(){return card.number();} public String rarity(){return card.rarity();} public String supertype(){return card.supertype();} public String subtypes(){return String.join(" ",card.subtypes());} public String types(){return String.join(" ",card.types());} public String hp(){return card.hp();} public String rules(){return card.rulesText();} public String evolves(){return card.evolvesFrom()+" "+String.join(" ",card.evolvesTo());} public String weaknesses(){return String.join(" ",card.weaknesses());} public String resistances(){return String.join(" ",card.resistances());}
    }
    private record StackView(CompoundTag tag) implements View {
        private String s(String k){return tag.getString(k).orElse("");} private String l(String k){ListTag list=tag.getList(k).orElse(null); if(list==null)return ""; ArrayList<String> out=new ArrayList<>(); for(int i=0;i<list.size();i++) list.getString(i).ifPresent(out::add); return String.join(" ",out);}
        public String name(){return s("name");} public String set(){return s("set");} public String number(){return s("collector_number");} public String rarity(){return s("rarity");} public String supertype(){return s("supertype");} public String subtypes(){return l("subtypes");} public String types(){return l("pokemon_types");} public String hp(){return s("hp");} public String rules(){return s("oracle_text");} public String evolves(){return s("evolves_from")+" "+l("evolves_to");} public String weaknesses(){return l("weaknesses");} public String resistances(){return l("resistances");}
    }
    private PokemonCardSearch() {}
}
