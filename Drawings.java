package com.cizim;

import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;

/** Çizimler bellekte tutulur (sunucu kapanınca silinir). */
public final class Drawings {
    private Drawings() {}

    private static final Map<Integer, Drawing> MAP = new LinkedHashMap<>();
    private static int next = 1;

    public static int add(Drawing d) {
        int id = next++;
        MAP.put(id, d);
        while (MAP.size() > 200) {
            Iterator<Integer> it = MAP.keySet().iterator();
            it.next();
            it.remove();
        }
        return id;
    }

    public static Drawing get(int id) {
        return MAP.get(id);
    }
}
