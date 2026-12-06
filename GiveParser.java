package com.cizim;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;

/** "elmas kılıç keskinlik 5 alev 2" yazısını büyülü eşya /give komutuna çevirir. */
public final class GiveParser {
    private GiveParser() {}

    private static final Map<String, String> ENCH = new LinkedHashMap<>();
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");

    static {
        ENCH.put("keskinlik", "sharpness");
        ENCH.put("alev", "fire_aspect");
        ENCH.put("dayaniklilik", "unbreaking");
        ENCH.put("onarma", "mending");
        ENCH.put("verimlilik", "efficiency");
        ENCH.put("servet", "fortune");
        ENCH.put("ipek", "silk_touch");
        ENCH.put("koruma", "protection");
        ENCH.put("geritepme", "knockback");
        ENCH.put("itme", "knockback");
        ENCH.put("yagma", "looting");
        ENCH.put("guc", "power");
        ENCH.put("sonsuzluk", "infinity");
        ENCH.put("ates", "flame");
        ENCH.put("vurma", "punch");
        ENCH.put("dikenli", "thorns");
    }

    private static boolean isNum(String s) {
        return s.matches("\\d{1,3}");
    }

    public static boolean hasEnchants(String hint) {
        for (String t : ItemResolver.normalize(hint).split(" ")) if (ENCH.containsKey(t)) return true;
        return false;
    }

    /** Eşya bulunamazsa null. */
    public static String build(String playerName, String hint) {
        if (!NAME.matcher(playerName).matches()) return null;
        String[] t = ItemResolver.normalize(hint).split(" ");
        List<String> itemWords = new ArrayList<>();
        StringBuilder ench = new StringBuilder();
        for (int i = 0; i < t.length; i++) {
            String tok = t[i];
            if (tok.isEmpty() || tok.equals("enchant") || tok.equals("buyu") || tok.equals("ve") || isNum(tok)) continue;
            String id = ENCH.get(tok);
            if (id == null) {
                itemWords.add(tok);
                continue;
            }
            int level = (id.equals("silk_touch") || id.equals("mending") || id.equals("infinity") || id.equals("flame")) ? 1 : 5;
            if (i + 1 < t.length && isNum(t[i + 1])) {
                level = Math.max(1, Math.min(255, Integer.parseInt(t[i + 1])));
                i++;
            }
            if (ench.length() > 0) ench.append(',');
            ench.append(id).append(':').append(level);
        }
        String itemHint = String.join(" ", itemWords);
        Item item = ItemResolver.fromHint(itemHint);
        if (item == null || ench.length() == 0) return null;
        String id = BuiltInRegistries.ITEM.getKey(item).toString();
        String shown = itemHint.replaceAll("[^a-z0-9 ]", "");
        return "give " + playerName + " " + id + "[enchantments={" + ench + "},custom_name={text:\"Büyülü " + shown
                + "\",color:\"light_purple\",italic:false}] 1";
    }
}
