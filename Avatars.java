package com.cizim;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import javax.imageio.ImageIO;
import net.minecraft.resources.Identifier;

/** Damga için 16x32 avatar (palet indeksi, 21 = saydam). */
public final class Avatars {
    private Avatars() {}

    public static final int SW = 16, SH = 32;
    private static final Map<String, byte[]> CACHE = new HashMap<>();
    private static final int[] BODY = {6, 5, 13, 9, 16, 7, 12, 17};

    private static final Map<String, byte[]> FALL = new HashMap<>();
    private static final Map<String, Long> RETRY = new HashMap<>();

    /** Önce oyuncunun gerçek skini; okunamazsa hazır PNG, o da yoksa otomatik figür. */
    public static byte[] sprite(String name, Identifier skinTex) {
        String key = name.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_]", "");
        byte[] real = CACHE.get(key);
        if (real != null) return real;

        long now = System.currentTimeMillis();
        if (skinTex != null && now - RETRY.getOrDefault(key, 0L) > 2000) {
            RETRY.put(key, now);
            int[] f = SkinStamp.front(skinTex);
            if (f != null) {
                byte[] spr = new byte[SW * SH];
                for (int i = 0; i < spr.length; i++) spr[i] = (byte) (f[i] < 0 ? Palette.EMPTY : f[i]);
                CACHE.put(key, spr);
                return spr;
            }
        }

        byte[] fb = FALL.get(key);
        if (fb == null) {
            fb = fromImage(key);
            if (fb == null) fb = procedural(key);
            FALL.put(key, fb);
        }
        return fb;
    }

    private static byte[] fromImage(String key) {
        try {
            BufferedImage img = null;
            String b64 = AvatarData.get(key);
            if (b64 != null) {
                img = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(b64)));
            }
            if (img == null) {
                try (InputStream in = Avatars.class.getResourceAsStream("/assets/cizim/avatars/" + key + ".png")) {
                    if (in != null) img = ImageIO.read(in);
                }
            }
            if (img == null) return null;

            int w = img.getWidth(), h = img.getHeight();
            int[] corners = {img.getRGB(0, 0), img.getRGB(w - 1, 0), img.getRGB(0, h - 1), img.getRGB(w - 1, h - 1)};
            boolean keyed = corners[0] == corners[1] && corners[1] == corners[2] && corners[2] == corners[3]
                    && (corners[0] >>> 24) == 255;
            byte[] out = new byte[SW * SH];
            for (int y = 0; y < SH; y++) {
                for (int x = 0; x < SW; x++) {
                    int argb = img.getRGB(Math.min(w - 1, x * w / SW), Math.min(h - 1, y * h / SH));
                    if ((argb >>> 24) < 128 || (keyed && argb == corners[0])) {
                        out[y * SW + x] = (byte) Palette.EMPTY;
                    } else {
                        out[y * SW + x] = (byte) nearest(argb);
                    }
                }
            }
            return out;
        } catch (Throwable t) {
            return null;
        }
    }

    private static int nearest(int argb) {
        int r = (argb >> 16) & 0xFF, g = (argb >> 8) & 0xFF, b = argb & 0xFF;
        int best = 0;
        long bestD = Long.MAX_VALUE;
        for (int i = 0; i < Palette.COLORS.length; i++) {
            int c = Palette.COLORS[i];
            int dr = r - ((c >> 16) & 0xFF), dg = g - ((c >> 8) & 0xFF), db = b - (c & 0xFF);
            long d = (long) dr * dr + (long) dg * dg + (long) db * db;
            if (d < bestD) {
                bestD = d;
                best = i;
            }
        }
        return best;
    }

    /** Bloklu, siyah çerçeveli basit figür (resim ve skin yoksa). */
    private static byte[] procedural(String key) {
        byte[] s = new byte[SW * SH];
        java.util.Arrays.fill(s, (byte) Palette.EMPTY);
        int body = BODY[Math.floorMod(key.hashCode(), BODY.length)];
        int[][] parts = {{4, 0, 8, 8}, {4, 8, 8, 12}, {0, 8, 4, 12}, {12, 8, 4, 12}, {4, 20, 4, 12}, {8, 20, 4, 12}};
        for (int[] p : parts) {
            for (int y = p[1]; y < p[1] + p[3]; y++) {
                for (int x = p[0]; x < p[0] + p[2]; x++) {
                    boolean edge = x == p[0] || y == p[1] || x == p[0] + p[2] - 1 || y == p[1] + p[3] - 1;
                    s[y * SW + x] = (byte) (edge ? 0 : body);
                }
            }
        }
        s[3 * SW + 6] = 0;
        s[3 * SW + 9] = 0;
        s[5 * SW + 7] = 0;
        s[5 * SW + 8] = 0;
        return s;
    }
}
