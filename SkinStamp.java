package com.cizim;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** Oyuncu skininin ön görünüşünü (16x32) palet renklerine çevirir. */
public final class SkinStamp {
    private SkinStamp() {}

    /** Renkler ters (mavi/turuncu karışık) çıkarsa true yap. */
    private static final boolean ABGR = false;

    /** @return 16*32 palet indeksi (-1 = saydam), okunamazsa null */
    public static int[] front(Identifier tex) {
        try {
            AbstractTexture t = Minecraft.getInstance().getTextureManager().getTexture(tex);
            if (!(t instanceof DynamicTexture dt)) return null;
            NativeImage img = dt.getPixels();
            if (img == null) return null;
            boolean modern = img.getHeight() >= 64;

            int[] out = new int[16 * 32];
            java.util.Arrays.fill(out, -1);

            // hedef x, hedef y, genişlik, yükseklik, kaynak u, v (taban), overlay u, v
            int[][] parts = {
                    {4, 0, 8, 8, 8, 8, 40, 8},
                    {4, 8, 8, 12, 20, 20, 20, 36},
                    {0, 8, 4, 12, 44, 20, 44, 36},
                    {12, 8, 4, 12, modern ? 36 : 44, modern ? 52 : 20, modern ? 52 : 44, modern ? 52 : 36},
                    {4, 20, 4, 12, 4, 20, 4, 36},
                    {8, 20, 4, 12, modern ? 20 : 4, modern ? 52 : 20, modern ? 4 : 4, modern ? 52 : 36}
            };
            for (int[] p : parts) {
                for (int y = 0; y < p[3]; y++) {
                    for (int x = 0; x < p[2]; x++) {
                        int base = read(img, p[4] + x, p[5] + y);
                        int over = read(img, p[6] + x, p[7] + y);
                        int c = (over >>> 24) >= 128 ? over : base;
                        if ((c >>> 24) < 128) continue;
                        out[(p[1] + y) * 16 + p[0] + x] = nearest(c);
                    }
                }
            }
            return out;
        } catch (Throwable e) {
            return null;
        }
    }

    private static int read(NativeImage img, int x, int y) {
        if (x < 0 || y < 0 || x >= img.getWidth() || y >= img.getHeight()) return 0;
        int p = img.getPixel(x, y);
        if (ABGR) {
            int a = p >>> 24, b = (p >> 16) & 0xFF, g = (p >> 8) & 0xFF, r = p & 0xFF;
            return (a << 24) | (r << 16) | (g << 8) | b;
        }
        return p;
    }

    static int nearest(int argb) {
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
}
