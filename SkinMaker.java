package com.cizim;

import java.util.Arrays;

/** Çizimdeki karakteri 64x64 Minecraft skin düzenine yerleştirir (palet indeksleri, 21 = saydam). */
public final class SkinMaker {
    private SkinMaker() {}

    private static final int SKIN_TONE = 20;
    private static final int SW = 16, SH = 32;

    /** Damga alanı biliniyorsa birebir oturtur: sadece ön yüzler değişir, geri kalan orijinal skin kalır. */
    public static byte[] make(byte[] px, int[] rect) {
        if (rect == null || rect.length != 4 || rect[2] < 4 || rect[3] < 8) return make(px);
        int W = Palette.W, H = Palette.H;
        int[] full = Model.cleaned(px);
        int rx = rect[0], ry = rect[1], rw = rect[2], rh = rect[3];

        int[] spr = new int[SW * SH];
        for (int y = 0; y < SH; y++) {
            for (int x = 0; x < SW; x++) {
                int x0 = rx + x * rw / SW, x1 = Math.max(x0 + 1, rx + (x + 1) * rw / SW);
                int y0 = ry + y * rh / SH, y1 = Math.max(y0 + 1, ry + (y + 1) * rh / SH);
                int[] counts = new int[Palette.EMPTY];
                int best = -1;
                for (int yy = y0; yy < y1; yy++) {
                    for (int xx = x0; xx < x1; xx++) {
                        if (xx < 0 || yy < 0 || xx >= W || yy >= H) continue;
                        int c = full[yy * W + xx];
                        if (c < 0 || c >= Palette.EMPTY) continue;
                        counts[c]++;
                        if (best < 0 || counts[c] > counts[best]) best = c;
                    }
                }
                spr[y * SW + x] = best;
            }
        }

        byte[] skin = new byte[64 * 64];
        Arrays.fill(skin, (byte) Palette.EMPTY);
        front(skin, spr, 4, 0, 0, 0, 8, 8, 8);      // kafa
        front(skin, spr, 4, 8, 16, 16, 8, 12, 4);   // gövde
        front(skin, spr, 0, 8, 40, 16, 4, 12, 4);   // sağ kol
        front(skin, spr, 12, 8, 32, 48, 4, 12, 4);  // sol kol
        front(skin, spr, 4, 20, 0, 16, 4, 12, 4);   // sağ bacak
        front(skin, spr, 8, 20, 16, 48, 4, 12, 4);  // sol bacak
        return skin;
    }

    private static void front(byte[] skin, int[] spr, int sx, int sy, int u, int v, int w, int h, int d) {
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                int c = spr[(sy + j) * SW + sx + i];
                if (c >= 0) set(skin, u + d + i, v + d + j, c);
            }
        }
    }

    public static byte[] make(byte[] px) {
        int W = Palette.W, H = Palette.H;
        int[] full = Model.cleaned(px);

        int minx = W, miny = H, maxx = -1, maxy = -1;
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                if (full[y * W + x] >= 0) {
                    minx = Math.min(minx, x);
                    miny = Math.min(miny, y);
                    maxx = Math.max(maxx, x);
                    maxy = Math.max(maxy, y);
                }
            }
        }
        if (maxx < 0) return null;

        double bw = maxx - minx + 1, bh = maxy - miny + 1;
        double scale = Math.max(bw / SW, bh / SH);
        double cx = minx + bw / 2.0, cy = miny + bh / 2.0;
        int[] spr = new int[SW * SH];
        for (int y = 0; y < SH; y++) {
            for (int x = 0; x < SW; x++) {
                int sx = (int) Math.floor(cx + (x + 0.5 - SW / 2.0) * scale);
                int sy = (int) Math.floor(cy + (y + 0.5 - SH / 2.0) * scale);
                spr[y * SW + x] = (sx < 0 || sy < 0 || sx >= W || sy >= H) ? -1 : full[sy * W + sx];
            }
        }

        byte[] skin = new byte[64 * 64];
        Arrays.fill(skin, (byte) Palette.EMPTY);

        box(skin, spr, 4, 0, 0, 0, 8, 8, 8);     // kafa
        box(skin, spr, 4, 8, 16, 16, 8, 12, 4);  // gövde
        box(skin, spr, 0, 8, 40, 16, 4, 12, 4);  // sağ kol
        box(skin, spr, 12, 8, 32, 48, 4, 12, 4); // sol kol
        box(skin, spr, 4, 20, 0, 16, 4, 12, 4);  // sağ bacak
        box(skin, spr, 8, 20, 16, 48, 4, 12, 4); // sol bacak
        return skin;
    }

    private static int src(int[] spr, int x, int y) {
        int c = spr[y * SW + x];
        return c < 0 ? SKIN_TONE : c;
    }

    private static void set(byte[] skin, int x, int y, int c) {
        if (x < 0 || y < 0 || x >= 64 || y >= 64) return;
        skin[y * 64 + x] = (byte) c;
    }

    /** Standart skin kutusu: (u,v) başlangıç, w x h x d boyut; ön yüz sprite'tan (sx,sy), diğer yüzler türetilir. */
    private static void box(byte[] skin, int[] spr, int sx, int sy, int u, int v, int w, int h, int d) {
        for (int j = 0; j < h; j++) {
            for (int i = 0; i < w; i++) {
                int c = src(spr, sx + i, sy + j);
                set(skin, u + d + i, v + d + j, c);            // ön
                set(skin, u + d + w + d + i, v + d + j, c);    // arka
            }
            int left = src(spr, sx, sy + j), right = src(spr, sx + w - 1, sy + j);
            for (int i = 0; i < d; i++) {
                set(skin, u + i, v + d + j, left);             // sağ yüz
                set(skin, u + d + w + i, v + d + j, right);    // sol yüz
            }
        }
        for (int i = 0; i < w; i++) {
            int top = src(spr, sx + i, sy), bottom = src(spr, sx + i, sy + h - 1);
            for (int j = 0; j < d; j++) {
                set(skin, u + d + i, v + j, top);              // üst
                set(skin, u + d + w + i, v + j, bottom);       // alt
            }
        }
    }
}
