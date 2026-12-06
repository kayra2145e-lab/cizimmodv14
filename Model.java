package com.cizim;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/** Çizimi blok display parçalarına çevirir (komut NBT metni üretir). */
public final class Model {
    private Model() {}

    private static final int[] STEPS = {2, 3, 4, 6};
    private static final int MAX_RECTS = 320;

    public static final class Opts {
        public boolean horizontal;
        public double size;
        public boolean billboard;
        public String tag;
        public String[] blocks = Palette.BLOCKS;
        public boolean[] drop = new boolean[Palette.EMPTY + 1];
        public double rowLimit = 1.0;

        public Opts(boolean horizontal, double size, boolean billboard, String tag) {
            this.horizontal = horizontal;
            this.size = size;
            this.billboard = billboard;
            this.tag = tag;
        }
    }

    /** Portal yürüyüşçüsü: siyah gövde = nether siğil bloğu, mor/pembe = portal. */
    public static String[] portalBlocks() {
        String[] b = Palette.BLOCKS.clone();
        b[0] = "nether_wart_block";
        b[15] = "nether_portal";
        b[16] = "nether_portal";
        return b;
    }

    private static String f(double v) {
        return String.format(Locale.ROOT, "%.4f", v) + "f";
    }

    /** Tam çözünürlükte renk dizisi; arka plan, bırakılan renkler ve satır sınırı temizlenir. */
    private static int[] clean(byte[] px, Opts o) {
        int W = Palette.W, H = Palette.H;
        int[] full = new int[W * H];
        for (int i = 0; i < full.length; i++) {
            int v = px[i] & 0xFF;
            full[i] = v < Palette.EMPTY ? v : -1;
        }

        // Kenarlara bağlı baskın rengi (gökyüzü gibi) arka plan sayıp sil
        int[] border = new int[Palette.EMPTY + 1];
        int borderTotal = 0;
        for (int x = 0; x < W; x++) {
            for (int y : new int[]{0, H - 1}) {
                borderTotal++;
                if (full[y * W + x] >= 0) border[full[y * W + x]]++;
            }
        }
        for (int y = 1; y < H - 1; y++) {
            for (int x : new int[]{0, W - 1}) {
                borderTotal++;
                if (full[y * W + x] >= 0) border[full[y * W + x]]++;
            }
        }
        int bg = -1, best = 0;
        for (int i = 0; i < border.length - 1; i++) {
            if (border[i] > best) {
                best = border[i];
                bg = i;
            }
        }
        if (bg >= 0 && best * 2 >= borderTotal) {
            ArrayDeque<int[]> st = new ArrayDeque<>();
            for (int x = 0; x < W; x++) {
                st.push(new int[]{x, 0});
                st.push(new int[]{x, H - 1});
            }
            for (int y = 0; y < H; y++) {
                st.push(new int[]{0, y});
                st.push(new int[]{W - 1, y});
            }
            while (!st.isEmpty()) {
                int[] p = st.pop();
                int x = p[0], y = p[1];
                if (x < 0 || y < 0 || x >= W || y >= H) continue;
                if (full[y * W + x] != bg) continue;
                full[y * W + x] = -1;
                st.push(new int[]{x + 1, y});
                st.push(new int[]{x - 1, y});
                st.push(new int[]{x, y + 1});
                st.push(new int[]{x, y - 1});
            }
        }

        for (int y = 0; y < H; y++) {
            for (int x = 0; x < W; x++) {
                int v = full[y * W + x];
                if (v < 0) continue;
                if (o.drop[v] || y >= H * o.rowLimit) full[y * W + x] = -1;
            }
        }
        return full;
    }

    /** Arka planı temizlenmiş tam çözünürlüklü renk dizisi (-1 = boş). */
    public static int[] cleaned(byte[] px) {
        return clean(px, new Opts(false, 1.0, false, ""));
    }

    public static int[] cleanDefault(byte[] px) {
        return clean(px, new Opts(false, 1, false, ""));
    }

    private static int[][] grid(int[] full, int step) {
        int gw = Palette.W / step, gh = Palette.H / step;
        int[][] g = new int[gh][gw];
        for (int cy = 0; cy < gh; cy++) {
            for (int cx = 0; cx < gw; cx++) {
                int[] counts = new int[Palette.EMPTY];
                int nonEmpty = 0;
                for (int dy = 0; dy < step; dy++) {
                    for (int dx = 0; dx < step; dx++) {
                        int idx = full[(cy * step + dy) * Palette.W + cx * step + dx];
                        if (idx >= 0) {
                            counts[idx]++;
                            nonEmpty++;
                        }
                    }
                }
                if (nonEmpty * 2 < step * step) {
                    g[cy][cx] = -1;
                } else {
                    int best = 0;
                    for (int i = 1; i < counts.length; i++) if (counts[i] > counts[best]) best = i;
                    g[cy][cx] = best;
                }
            }
        }
        return g;
    }

    /** {x, y, w, h, renk} dikdörtgenleri */
    private static List<int[]> rects(int[][] g) {
        int gh = g.length, gw = g[0].length;
        List<int[]> all = new ArrayList<>();
        Map<String, int[]> open = new HashMap<>();
        for (int y = 0; y < gh; y++) {
            Map<String, int[]> next = new HashMap<>();
            int x = 0;
            while (x < gw) {
                int c = g[y][x];
                if (c < 0) {
                    x++;
                    continue;
                }
                int x2 = x + 1;
                while (x2 < gw && g[y][x2] == c) x2++;
                int len = x2 - x;
                String key = x + "," + len + "," + c;
                int[] r = open.get(key);
                if (r != null && r[1] + r[3] == y) {
                    r[3]++;
                } else {
                    r = new int[]{x, y, len, 1, c};
                    all.add(r);
                }
                next.put(key, r);
                x = x2;
            }
            open = next;
        }
        return all;
    }

    private static String blockState(String id) {
        if (id.equals("nether_portal")) {
            return "{Name:\"minecraft:nether_portal\",Properties:{axis:\"x\"}}";
        }
        return "{Name:\"minecraft:" + id + "\"}";
    }

    /** Eski çağrı biçimi. */
    public static String passengers(byte[] px, boolean horizontal, double size, boolean billboard, String tag) {
        return passengers(px, new Opts(horizontal, size, billboard, tag));
    }

    public static String strands(String tag) {
        return strings(2.3, -3.0, tag);
    }

    public static String passengers(byte[] px, Opts o) {
        int[] full = clean(px, o);
        int[][] g = null;
        List<int[]> rects = null;
        for (int step : STEPS) {
            g = grid(full, step);
            rects = rects(g);
            if (rects.size() <= MAX_RECTS) break;
        }
        int gh = g.length, gw = g[0].length;
        double s = o.horizontal ? o.size / gw : o.size / gh;

        StringBuilder sb = new StringBuilder();
        for (int[] r : rects) {
            int x0 = r[0], y0 = r[1], w = r[2], h = r[3], c = r[4];
            double tx, ty, tz, sx, sy, sz;
            if (o.horizontal) {
                tx = (x0 - gw / 2.0) * s;
                ty = 0;
                tz = (y0 - gh / 2.0) * s;
                sx = w * s;
                sy = 0.08;
                sz = h * s;
            } else {
                tx = (x0 - gw / 2.0) * s;
                ty = (gh - (y0 + h)) * s;
                tz = -0.04;
                sx = w * s;
                sy = h * s;
                sz = 0.08;
            }
            if (sb.length() > 0) sb.append(',');
            sb.append("{id:\"minecraft:block_display\",block_state:").append(blockState(o.blocks[c]))
                    .append(",brightness:{sky:15,block:15},view_range:3.0f,");
            if (o.billboard && !o.horizontal) sb.append("billboard:\"vertical\",");
            sb.append("transformation:{left_rotation:[0f,0f,0f,1f],right_rotation:[0f,0f,0f,1f],scale:[")
                    .append(f(sx)).append(',').append(f(sy)).append(',').append(f(sz))
                    .append("],translation:[")
                    .append(f(tx)).append(',').append(f(ty)).append(',').append(f(tz))
                    .append("]},Tags:[\"").append(o.tag).append("\"]}");
        }
        return sb.toString();
    }

    /** Paraşüt ipleri: kubbe kenarından oyuncunun göğsüne ince çubuklar. */
    public static String strings(double radius, double bottomY, String tag) {
        StringBuilder sb = new StringBuilder();
        int n = 8;
        for (int k = 0; k < n; k++) {
            double a = Math.PI * 2 * k / n;
            double sx = Math.cos(a) * radius, sz = Math.sin(a) * radius;
            double dx = -sx, dy = bottomY, dz = -sz;
            double len = Math.sqrt(dx * dx + dy * dy + dz * dz);
            double ux = dx / len, uy = dy / len, uz = dz / len;
            // +Y ekseninden (ux,uy,uz) yönüne dönüş kuaterniyonu
            double ax = uz, az = -ux;
            double sinT = Math.sqrt(ax * ax + az * az);
            double qx, qy = 0, qz, qw;
            if (sinT < 1e-6) {
                qx = 1;
                qz = 0;
                qw = 0;
            } else {
                double cosT = uy;
                double sh = Math.sqrt(Math.max(0, (1 - cosT) / 2));
                qw = Math.sqrt(Math.max(0, (1 + cosT) / 2));
                qx = ax / sinT * sh;
                qz = az / sinT * sh;
            }
            if (sb.length() > 0) sb.append(',');
            sb.append("{id:\"minecraft:block_display\",block_state:{Name:\"minecraft:black_concrete\"},")
                    .append("brightness:{sky:15,block:15},view_range:3.0f,")
                    .append("transformation:{left_rotation:[").append(f(qx)).append(',').append(f(qy)).append(',')
                    .append(f(qz)).append(',').append(f(qw)).append("],right_rotation:[0f,0f,0f,1f],scale:[0.03f,")
                    .append(f(len)).append(",0.03f],translation:[").append(f(sx)).append(",0f,").append(f(sz))
                    .append("]},Tags:[\"").append(tag).append("\"]}");
        }
        return sb.toString();
    }

    private static double[] qAxis(double ax, double ay, double az, double ang) {
        double s = Math.sin(ang / 2);
        return new double[]{ax * s, ay * s, az * s, Math.cos(ang / 2)};
    }

    private static double[] qmul(double[] a, double[] b) {
        return new double[]{
                a[3] * b[0] + a[0] * b[3] + a[1] * b[2] - a[2] * b[1],
                a[3] * b[1] - a[0] * b[2] + a[1] * b[3] + a[2] * b[0],
                a[3] * b[2] + a[0] * b[1] - a[1] * b[0] + a[2] * b[3],
                a[3] * b[3] - a[0] * b[0] - a[1] * b[1] - a[2] * b[2]};
    }

    private static double[] qrot(double[] q, double vx, double vy, double vz) {
        double tx = 2 * (q[1] * vz - q[2] * vy), ty = 2 * (q[2] * vx - q[0] * vz), tz = 2 * (q[0] * vy - q[1] * vx);
        return new double[]{
                vx + q[3] * tx + (q[1] * tz - q[2] * ty),
                vy + q[3] * ty + (q[2] * tx - q[0] * tz),
                vz + q[3] * tz + (q[0] * ty - q[1] * tx)};
    }

    /** Gerçek paraşüt gibi kubbe: dilimli, eğimli şeritler + ipler. Renkler çizimden alınır. */
    public static String dome(byte[] px, String tag) {
        int[] full = cleanDefault(px);
        int[] cnt = new int[Palette.EMPTY];
        for (int y = 0; y < Palette.H / 2; y++) {
            for (int x = 0; x < Palette.W; x++) {
                int v = full[y * Palette.W + x];
                if (v > 0 && v < Palette.EMPTY) cnt[v]++;
            }
        }
        int c1 = -1, c2 = -1;
        for (int i = 0; i < cnt.length; i++) if (cnt[i] > 0 && (c1 < 0 || cnt[i] > cnt[c1])) c1 = i;
        for (int i = 0; i < cnt.length; i++) if (i != c1 && cnt[i] > 0 && (c2 < 0 || cnt[i] > cnt[c2])) c2 = i;
        if (c1 < 0) {
            c1 = 5;
            c2 = 3;
        } else if (c2 < 0) {
            c2 = (c1 == 3) ? 5 : 3;
        }

        final int rings = 6, gores = 14;
        final double R = 3.0, Hh = 1.6;
        double[] rr = new double[rings + 1], yy = new double[rings + 1];
        for (int i = 0; i <= rings; i++) {
            double b = (Math.PI / 2.0) * i / (rings + 0.6);
            rr[i] = R * Math.cos(b);
            yy[i] = Hh * Math.sin(b);
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < rings; i++) {
            double dr = rr[i] - rr[i + 1], dy = yy[i + 1] - yy[i];
            double len = Math.sqrt(dr * dr + dy * dy) * 1.06;
            double alpha = Math.atan2(dy, dr);
            double rmid = (rr[i] + rr[i + 1]) / 2, ymid = (yy[i] + yy[i + 1]) / 2;
            double width = 2 * Math.PI * rmid / gores * 1.08;
            double thick = 0.12;
            for (int k = 0; k < gores; k++) {
                double phi = 2 * Math.PI * k / gores;
                double theta = -(phi + Math.PI / 2);
                double[] q = qmul(qAxis(0, 1, 0, theta), qAxis(1, 0, 0, -alpha));
                double[] off = qrot(q, width / 2, thick / 2, len / 2);
                double tx = rmid * Math.cos(phi) - off[0];
                double ty = ymid - off[1];
                double tz = rmid * Math.sin(phi) - off[2];
                int c = (k % 2 == 0) ? c1 : c2;
                if (sb.length() > 0) sb.append(',');
                sb.append("{id:\"minecraft:block_display\",block_state:{Name:\"minecraft:").append(Palette.BLOCKS[c])
                        .append("\"},brightness:{sky:15,block:15},view_range:3.0f,transformation:{left_rotation:[")
                        .append(f(q[0])).append(',').append(f(q[1])).append(',').append(f(q[2])).append(',').append(f(q[3]))
                        .append("],right_rotation:[0f,0f,0f,1f],scale:[").append(f(width)).append(',').append(f(thick))
                        .append(',').append(f(len)).append("],translation:[").append(f(tx)).append(',').append(f(ty))
                        .append(',').append(f(tz)).append("]},Tags:[\"").append(tag).append("\"]}");
            }
        }
        sb.append(',').append(strings(2.9, -3.0, tag));
        return sb.toString();
    }
}
