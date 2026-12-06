package com.cizim;

import java.util.Arrays;

/** İpucu yazılmadıysa çizimin renklerine ve yerleşimine bakıp türü tahmin eder. */
public final class Recognizer {
    private Recognizer() {}

    public record Rec(Kind kind, String hint) {}

    public static Rec classify(byte[] px) {
        int W = Palette.W, H = Palette.H;
        int[] c = new int[Palette.EMPTY + 1];
        int n = 0, topRed = 0;
        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int i = px[y * W + x] & 0xFF;
                if (i >= Palette.EMPTY) continue;
                c[i]++;
                n++;
                if (y < H / 2 && (i == 4 || i == 5)) topRed++;
            }
        }
        if (n == 0) return new Rec(Kind.MARK, "");

        // En çok kullanılan renk %40'tan fazlaysa arka plan say, hesaptan çıkar
        int bg = 0;
        for (int i = 1; i < Palette.EMPTY; i++) if (c[i] > c[bg]) bg = i;
        if (c[bg] * 10 > n * 4) {
            n -= c[bg];
            c[bg] = 0;
        }
        if (n <= 0) n = 1;

        double purple = (c[15] + c[16]) / (double) n;
        double black = c[0] / (double) n;
        double red = (c[4] + c[5]) / (double) n;
        double skin = c[20] / (double) n;
        double pink = c[17] / (double) n;
        double fire = (c[5] + c[6] + c[7]) / (double) n;
        double brown = (c[18] + c[19]) / (double) n;

        if (purple >= 0.03 && black >= 0.15) return new Rec(Kind.PORTAL, "portal");
        if (red >= 0.04 && (c[4] + c[5]) > 0 && topRed >= 0.7 * (c[4] + c[5])) return new Rec(Kind.PARACHUTE, "parasut");
        if (skin >= 0.25) {
            if (pink >= 0.004) return new Rec(Kind.AVATAR, "avatar");
            return new Rec(Kind.CHAOS, "dev");
        }
        if (fire >= 0.35) return new Rec(Kind.FIRE, "ates");
        if (brown >= 0.04 && red >= 0.04) return new Rec(Kind.FLY_HOUSE, "ev");

        return new Rec(Kind.CHAOS, "#" + Arrays.hashCode(px));
    }
}
