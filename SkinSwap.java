package com.cizim;

import com.mojang.blaze3d.platform.NativeImage;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;

/** İstemci tarafı: oyuncunun skin dokusunu yerinde değiştirir / geri yükler. */
public final class SkinSwap {
    private SkinSwap() {}

    private static final Map<UUID, int[]> ORIGINAL = new HashMap<>();

    /** Ön yüz pikselinin üst katman (şapka, ceket...) karşılığı; yoksa null. */
    private static int[] overlayOf(int x, int y) {
        if (x >= 8 && x < 16 && y >= 8 && y < 16) return new int[]{x + 32, y};
        if (x >= 20 && x < 28 && y >= 20 && y < 32) return new int[]{x, y + 16};
        if (x >= 44 && x < 48 && y >= 20 && y < 32) return new int[]{x, y + 16};
        if (x >= 36 && x < 40 && y >= 52 && y < 64) return new int[]{x + 16, y};
        if (x >= 4 && x < 8 && y >= 20 && y < 32) return new int[]{x, y + 16};
        if (x >= 20 && x < 24 && y >= 52 && y < 64) return new int[]{x - 16, y};
        return null;
    }

    public static boolean handle(SkinSetPayload p) {
        try {
            UUID id = UUID.fromString(p.uuid());
            var conn = Minecraft.getInstance().getConnection();
            if (conn == null) return false;
            PlayerInfo info = conn.getPlayerInfo(id);
            if (info == null) return false;

            Identifier tex = info.getSkin().body().texturePath();
            AbstractTexture t = Minecraft.getInstance().getTextureManager().getTexture(tex);
            if (!(t instanceof DynamicTexture dt)) return false;
            NativeImage img = dt.getPixels();
            if (img == null || img.getWidth() != 64 || img.getHeight() < 64) return false;

            if (p.restore()) {
                int[] orig = ORIGINAL.remove(id);
                if (orig == null) return true;
                for (int y = 0; y < 64; y++) {
                    for (int x = 0; x < 64; x++) img.setPixel(x, y, orig[y * 64 + x]);
                }
                dt.upload();
                return true;
            }

            if (p.pixels().length != 64 * 64) return false;
            if (!ORIGINAL.containsKey(id)) {
                int[] orig = new int[64 * 64];
                for (int y = 0; y < 64; y++) {
                    for (int x = 0; x < 64; x++) orig[y * 64 + x] = img.getPixel(x, y);
                }
                ORIGINAL.put(id, orig);
            }
            int[] orig = ORIGINAL.get(id);
            // önce orijinale dön, sonra sadece değişen pikselleri yaz
            for (int y = 0; y < 64; y++) {
                for (int x = 0; x < 64; x++) img.setPixel(x, y, orig[y * 64 + x]);
            }
            for (int y = 0; y < 64; y++) {
                for (int x = 0; x < 64; x++) {
                    int idx = p.pixels()[y * 64 + x] & 0xFF;
                    if (idx >= Palette.COLORS.length) continue; // dokunma: orijinal kalsın
                    int[] ov = overlayOf(x, y);
                    int comp = orig[y * 64 + x];
                    if (ov != null) {
                        int o = orig[ov[1] * 64 + ov[0]];
                        if ((o >>> 24) >= 128) comp = o;
                    }
                    if ((comp >>> 24) >= 128 && SkinStamp.nearest(comp) == idx) continue; // değişmemiş piksel
                    img.setPixel(x, y, Palette.COLORS[idx]);
                    if (ov != null) img.setPixel(ov[0], ov[1], 0); // üstteki katman örtmesin
                }
            }
            dt.upload();
            return true;
        } catch (Throwable e) {
            return false;
        }
    }
}
