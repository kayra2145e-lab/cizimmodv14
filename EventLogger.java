package com.cizim;

import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import javax.imageio.ImageIO;
import net.fabricmc.loader.api.FabricLoader;

/** mod_logs/analysis.log ve mod_logs/drawings/*.png */
public final class EventLogger {
    private EventLogger() {}

    private static Path dir() throws Exception {
        Path d = FabricLoader.getInstance().getGameDir().resolve("mod_logs");
        Files.createDirectories(d.resolve("drawings"));
        return d;
    }

    public static double[] coord(net.minecraft.server.level.ServerPlayer p) {
        return new double[]{p.getX(), p.getY(), p.getZ()};
    }

    public static void log(String id, double[] c, String what, boolean ok) {
        log(id, c[0], c[1], c[2], what, ok);
    }

    /** [TIMESTAMP] [ENTITY_ID] [COORD_X,Y,Z] [RECOGNIZED_AS] -> SUCCESS/FAIL */
    public static void log(String id, double x, double y, double z, String what, boolean ok) {
        try {
            String line = String.format(Locale.ROOT, "[%s] [%s] [%.1f,%.1f,%.1f] [%s] -> %s%n",
                    LocalDateTime.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME), id, x, y, z, what,
                    ok ? "SUCCESS" : "FAIL");
            Files.writeString(dir().resolve("analysis.log"), line, StandardCharsets.UTF_8,
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    public static void saveDrawing(String player, byte[] px) {
        try {
            int scale = 8;
            BufferedImage img = new BufferedImage(Palette.W * scale, Palette.H * scale, BufferedImage.TYPE_INT_RGB);
            for (int y = 0; y < Palette.H; y++) {
                for (int x = 0; x < Palette.W; x++) {
                    int idx = px[y * Palette.W + x] & 0xFF;
                    int c = idx < Palette.COLORS.length ? Palette.COLORS[idx] : 0xFFFFFFFF;
                    for (int dy = 0; dy < scale; dy++)
                        for (int dx = 0; dx < scale; dx++)
                            img.setRGB(x * scale + dx, y * scale + dy, c);
                }
            }
            String ts = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
            File out = dir().resolve("drawings").resolve(ts + "-" + player.replaceAll("[^A-Za-z0-9_]", "_") + ".png").toFile();
            ImageIO.write(img, "png", out);
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
