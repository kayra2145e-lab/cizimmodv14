package com.cizim;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.Item;

public final class ItemResolver {
    private ItemResolver() {}

    private static final Map<String, String> TR = new HashMap<>();

    static {
        TR.put("elmas kilic", "diamond_sword");
        TR.put("elmas kazma", "diamond_pickaxe");
        TR.put("elmas balta", "diamond_axe");
        TR.put("elmas kurek", "diamond_shovel");
        TR.put("elmas", "diamond");
        TR.put("demir kilic", "iron_sword");
        TR.put("demir kazma", "iron_pickaxe");
        TR.put("netherite kilic", "netherite_sword");
        TR.put("odun kilic", "wooden_sword");
        TR.put("tas kilic", "stone_sword");
        TR.put("altin elma", "golden_apple");
        TR.put("elma", "apple");
        TR.put("ekmek", "bread");
        TR.put("biftek", "cooked_beef");
        TR.put("yay", "bow");
        TR.put("ok", "arrow");
        TR.put("tnt", "tnt");
        TR.put("ender incisi", "ender_pearl");
        TR.put("totem", "totem_of_undying");
        TR.put("kalkan", "shield");
        TR.put("kanat", "elytra");
        TR.put("elytra", "elytra");
        TR.put("zumrut", "emerald");
        TR.put("havai fisek", "firework_rocket");
        TR.put("kova", "bucket");
        TR.put("su kovasi", "water_bucket");
        TR.put("lav kovasi", "lava_bucket");
        TR.put("ip", "string");
        TR.put("orumcek agi", "cobweb");
        TR.put("tuy", "feather");
        TR.put("pusula", "compass");
        TR.put("harita", "map");
        TR.put("kazma", "iron_pickaxe");
        TR.put("kilic", "iron_sword");
        TR.put("balta", "iron_axe");
        TR.put("zirh", "diamond_chestplate");
        TR.put("kask", "diamond_helmet");
        TR.put("bot", "diamond_boots");
        TR.put("pantolon", "diamond_leggings");
    }

    public static String normalize(String s) {
        if (s == null) return "";
        s = s.toLowerCase(Locale.ROOT).replace("i\u0307", "i").trim();
        s = s.replace('ı', 'i').replace('ş', 's').replace('ç', 'c')
                .replace('ğ', 'g').replace('ö', 'o').replace('ü', 'u');
        return s.replaceAll("\\s+", " ");
    }

    /** İpucundan eşya bulur, bulamazsa null döner. */
    public static Item fromHint(String hint) {
        String n = normalize(hint);
        if (n.isEmpty()) return null;

        String id = TR.get(n);
        if (id == null) id = n.replace(' ', '_');

        return byId(id);
    }

    public static Item byId(String path) {
        Identifier ident = Identifier.tryParse(path.contains(":") ? path : "minecraft:" + path);
        if (ident == null) return null;
        if (!BuiltInRegistries.ITEM.containsKey(ident)) return null;
        return BuiltInRegistries.ITEM.getValue(ident);
    }
}
