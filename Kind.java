package com.cizim;

import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

public enum Kind {
    PARACHUTE("Paraşüt", "parasut", Items.FEATHER),
    FLY_HOUSE("Uçan Ev", "ucan_ev", Items.PAPER),
    AVATAR("Avatar", "avatar", Items.AMETHYST_SHARD),
    PORTAL("Portal", "portal", Items.ECHO_SHARD),
    FIRE("Ateş Halkası", "ates", Items.BLAZE_POWDER),
    SWING("Zıplama", "ziplama", Items.SLIME_BALL),
    MARK("İşaret", "isaret", Items.GLOWSTONE_DUST),
    CHAOS("Kaos", "kaos", Items.NETHER_STAR),
    HAND("El", "el", Items.LEATHER),
    TNT_RAIN("TNT Yağmuru", "tnt", Items.GUNPOWDER),
    LIGHTNING("Yıldırım", "yildirim", Items.COPPER_INGOT),
    METEOR("Meteor", "meteor", Items.MAGMA_CREAM),
    CAGE("Kafes", "kafes", Items.IRON_NUGGET),
    FREEZE("Dondurma", "dondur", Items.QUARTZ),
    ORBITAL("Orbital Strike", "orbital", Items.FISHING_ROD),
    TABLET("Tablet", "tablet", Items.PRISMARINE_CRYSTALS),
    BUFF("Efekt", "efekt", Items.SUGAR);

    public final String label;
    public final String key;
    public final Item base;

    Kind(String label, String key, Item base) {
        this.label = label;
        this.key = key;
        this.base = base;
    }

    /** Kafanın üstünde hologram gösterilmeyen türler. */
    public boolean headModel() {
        return this == MARK || this == CHAOS || this == SWING || this == TNT_RAIN || this == LIGHTNING
                || this == METEOR || this == FREEZE || this == CAGE;
    }

    /** "kalıcı" gibi kelimeler: etki ölene kadar sürer. */
    public static boolean permanent(String hint) {
        String n = ItemResolver.normalize(hint);
        return n.contains("kalici") || n.contains("olene kadar") || n.contains("surekli") || n.contains("sonsuz");
    }

    /** Kalıcılık kelimelerini çıkarıp geri kalan ipucunu verir. */
    public static String stripPermanent(String hint) {
        String n = ItemResolver.normalize(hint);
        n = n.replace("olene kadar", " ");
        StringBuilder sb = new StringBuilder();
        for (String t : n.split(" ")) {
            if (t.equals("kalici") || t.equals("surekli") || t.equals("sonsuz") || t.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(t);
        }
        return sb.toString();
    }

    /** İpucu yazısından türü bulur, bulamazsa null. */
    public static Kind classify(String hint) {
        String n = ItemResolver.normalize(hint);
        if (n.isEmpty()) return null;
        Set<String> t = new HashSet<>(Arrays.asList(n.split(" ")));

        if (n.contains("parasut")) return PARACHUTE;
        if (n.contains("orbital") || n.contains("strike") || t.contains("olta")) return ORBITAL;
        if (n.contains("tablet") || n.contains("kamera") || t.contains("izle") || n.contains("gozetle")) return TABLET;
        if (n.contains("efekt") || n.contains("effect")) return BUFF;
        if (n.contains("portal") || t.contains("kapi")) return PORTAL;
        if (t.contains("el") || t.contains("eli") || t.contains("kol") || n.contains("tutan")
                || n.contains("yumruk") || n.contains("yakala")) return HAND;
        if (n.contains("bikini") || n.contains("skin") || n.contains("avatar") || n.contains("kiyafet")
                || n.contains("elbise") || n.contains("vucut") || n.contains("giysi")
                || n.contains("kostum") || n.contains("mayo")) return AVATAR;
        if (n.contains("ucan") || n.contains("ucak") || n.contains("balon") || n.contains("helikopter")
                || t.contains("ev") || t.contains("bina") || t.contains("kule") || t.contains("ucus")) return FLY_HOUSE;
        if (t.contains("tnt") || n.contains("bomba") || n.contains("patlay") || n.contains("dinamit")) return TNT_RAIN;
        if (n.contains("simsek") || n.contains("yildirim") || n.contains("gurultu") || n.contains("elektrik")) return LIGHTNING;
        if (n.contains("meteor") || n.contains("ates topu") || n.contains("fireball") || n.contains("asteroid")) return METEOR;
        if (n.contains("yagmur")) return TNT_RAIN;
        if (n.contains("kafes") || n.contains("hapis") || n.contains("tuzak") || n.contains("kapan") || n.contains("zindan")) return CAGE;
        if (n.contains("dondur") || n.contains("buz") || n.contains("donmus") || n.contains("soguk") || n.contains("kutup")) return FREEZE;
        if (n.contains("ates") || n.contains("alev") || n.contains("yangin") || n.contains("lav")) return FIRE;
        if (n.contains("orumcek") || t.contains("ip") || n.contains("firla") || n.contains("zipla")) return SWING;
        return null;
    }
}
