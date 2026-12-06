package com.cizim;

import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.server.MinecraftServer;

/** "hız 3 60 güç 2" gibi yazıları efekt komutlarına çevirir (seviye, saniye). */
public final class BuffParser {
    private BuffParser() {}

    private static final Map<String, String> EFF = new LinkedHashMap<>();

    static {
        EFF.put("hiz", "speed");
        EFF.put("guc", "strength");
        EFF.put("ziplama", "jump_boost");
        EFF.put("zipla", "jump_boost");
        EFF.put("gorunmez", "invisibility");
        EFF.put("yenilenme", "regeneration");
        EFF.put("can", "regeneration");
        EFF.put("direnc", "resistance");
        EFF.put("ates", "fire_resistance");
        EFF.put("solunum", "water_breathing");
        EFF.put("gece", "night_vision");
        EFF.put("uc", "levitation");
        EFF.put("parlama", "glowing");
        EFF.put("sans", "luck");
        EFF.put("doygunluk", "saturation");
        EFF.put("kalp", "health_boost");
        EFF.put("acele", "haste");
        EFF.put("yavasdusus", "slow_falling");
    }

    private static boolean isNum(String s) {
        return s.matches("\\d{1,4}");
    }

    public static int count(String hint) {
        int n = 0;
        for (String t : ItemResolver.normalize(hint).split(" ")) if (EFF.containsKey(t)) n++;
        return n;
    }

    /** Uygulanan efekt sayısını döndürür. */
    public static int apply(MinecraftServer s, String selector, String hint) {
        String[] t = ItemResolver.normalize(hint).split(" ");
        int applied = 0;
        for (int i = 0; i < t.length; i++) {
            String id = EFF.get(t[i]);
            if (id == null) continue;
            int level = 2, secs = 60;
            if (i + 1 < t.length && isNum(t[i + 1])) {
                level = Integer.parseInt(t[i + 1]);
                i++;
                if (i + 1 < t.length && isNum(t[i + 1])) {
                    secs = Integer.parseInt(t[i + 1]);
                    i++;
                }
            }
            level = Math.max(1, Math.min(10, level));
            secs = Math.max(1, Math.min(3600, secs));
            FxManager.exec(s, "effect give " + selector + " minecraft:" + id + " " + secs + " " + (level - 1) + " true");
            applied++;
        }
        return applied;
    }
}
