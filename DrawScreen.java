package com.cizim;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class DrawScreen extends Screen {
    private static final String[] MODES = {"Otomatik", "Eşya", "Paraşüt", "Uçan Ev", "Avatar", "Portal", "Ateş", "Zıplama", "İşaret", "Kaos", "El", "TNT", "Yıldırım", "Meteor", "Kafes", "Dondur", "Orbital", "Tablet", "Efekt"};
    private static final int W = Palette.W;
    private static final int H = Palette.H;

    private final byte[] px = new byte[W * H];
    private final Deque<byte[]> undo = new ArrayDeque<>();

    private int tool = 0;      // 0 kalem, 1 silgi, 2 kova
    private int color = 0;
    private int size = 1;
    private int mode = 0;
    private String stamp = "";
    private String targetName = "";
    private int stampScale = 2;
    private int[] lastRect = null;
    private static final double[] SC = {0.5, 0.75, 1.0, 1.5, 2.0};
    private byte[] curSprite;
    private String curSpriteFor = "";

    private boolean painting = false;
    private int paintButton = 0;
    private int lastX = -1, lastY = -1;
    private int skinScroll = 0;

    private int cell = 2, cx0 = 64, cy0 = 18;
    private int rightX = 0;
    private int skinGridY = 152;

    private EditBox hint;
    private String hintText = "";
    private Button toolBtn1, toolBtn2, toolBtn3, sizeBtn, modeBtn;

    public DrawScreen() {
        super(Component.literal("Çizim"));
        Arrays.fill(px, (byte) Palette.EMPTY);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    protected void init() {
        if (hint != null) hintText = hint.getValue();

        int rightW = 96;
        rightX = this.width - rightW - 6;
        int canvasLeft = 8 + 3 * 16 + 8;
        int availW = rightX - 8 - canvasLeft;
        int availH = this.height - 28 - 24;
        cell = Math.max(1, Math.min(availW / W, availH / H));
        cx0 = canvasLeft;
        cy0 = 18;

        int y = 18;
        toolBtn1 = addRenderableWidget(Button.builder(Component.literal("Kalem"), b -> { tool = 0; updateLabels(); })
                .bounds(rightX, y, rightW, 18).build());
        y += 20;
        toolBtn2 = addRenderableWidget(Button.builder(Component.literal("Silgi"), b -> { tool = 1; updateLabels(); })
                .bounds(rightX, y, rightW, 18).build());
        y += 20;
        toolBtn3 = addRenderableWidget(Button.builder(Component.literal("Kova"), b -> { tool = 2; updateLabels(); })
                .bounds(rightX, y, rightW, 18).build());
        y += 20;
        sizeBtn = addRenderableWidget(Button.builder(Component.literal("Boyut: " + size), b -> {
            size = size % 6 + 1;
            updateLabels();
        }).bounds(rightX, y, rightW, 18).build());
        y += 22;
        addRenderableWidget(Button.builder(Component.literal("Geri Al"), b -> undoLast())
                .bounds(rightX, y, rightW, 18).build());
        y += 20;
        addRenderableWidget(Button.builder(Component.literal("Temizle"), b -> {
            pushUndo();
            Arrays.fill(px, (byte) Palette.EMPTY);
            lastRect = null;
        }).bounds(rightX, y, rightW, 18).build());
        skinGridY = y + 28;

        int by = this.height - 24;
        addRenderableWidget(Button.builder(
                Component.literal("OLUŞTUR").withStyle(ChatFormatting.GREEN, ChatFormatting.BOLD),
                b -> submit()).bounds(rightX, by, rightW, 20).build());
        modeBtn = addRenderableWidget(Button.builder(Component.literal("Mod: " + MODES[mode]), b -> {
            mode = (mode + 1) % MODES.length;
            updateLabels();
        }).bounds(rightX - 4 - 110, by, 110, 20).build());

        hint = new EditBox(this.font, 8, by, rightX - 4 - 110 - 4 - 8, 20, Component.literal("İpucu"));
        hint.setMaxLength(80);
        hint.setHint(Component.literal("İpucu (isteğe bağlı)"));
        hint.setValue(hintText);
        addRenderableWidget(hint);

        updateLabels();
    }

    private void updateLabels() {
        String[] names = {"Kalem", "Silgi", "Kova"};
        Button[] btns = {toolBtn1, toolBtn2, toolBtn3};
        for (int i = 0; i < 3; i++) {
            btns[i].setMessage(tool == i ? Component.literal(names[i]).withStyle(ChatFormatting.YELLOW) : Component.literal(names[i]));
        }
        sizeBtn.setMessage(Component.literal("Boyut: " + size));
        modeBtn.setMessage(Component.literal("Mod: " + MODES[mode]));
    }

    private void submit() {
        ClientPlayNetworking.send(new DrawSubmitPayload(px.clone(), hint.getValue(), targetName + rectSuffix(), mode));
        this.onClose();
    }

    // ---------- Geri al / boyama ----------

    private void pushUndo() {
        undo.push(px.clone());
        while (undo.size() > 30) undo.removeLast();
    }

    private void undoLast() {
        if (!undo.isEmpty()) {
            byte[] prev = undo.pop();
            System.arraycopy(prev, 0, px, 0, px.length);
        }
    }

    private void put(int x, int y, int c) {
        if (x < 0 || y < 0 || x >= W || y >= H) return;
        px[y * W + x] = (byte) c;
    }

    private void brush(int cx, int cy, int c) {
        int start = -((size - 1) / 2);
        for (int dy = 0; dy < size; dy++)
            for (int dx = 0; dx < size; dx++)
                put(cx + start + dx, cy + start + dy, c);
    }

    private void line(int x0, int y0, int x1, int y1, int c) {
        int dx = Math.abs(x1 - x0), dy = -Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1, sy = y0 < y1 ? 1 : -1;
        int err = dx + dy;
        while (true) {
            brush(x0, y0, c);
            if (x0 == x1 && y0 == y1) break;
            int e2 = 2 * err;
            if (e2 >= dy) { err += dy; x0 += sx; }
            if (e2 <= dx) { err += dx; y0 += sy; }
        }
    }

    private void floodFill(int sx, int sy, int c) {
        if (sx < 0 || sy < 0 || sx >= W || sy >= H) return;
        int target = px[sy * W + sx] & 0xFF;
        if (target == c) return;
        ArrayDeque<int[]> stack = new ArrayDeque<>();
        stack.push(new int[]{sx, sy});
        while (!stack.isEmpty()) {
            int[] p = stack.pop();
            int x = p[0], y = p[1];
            if (x < 0 || y < 0 || x >= W || y >= H) continue;
            if ((px[y * W + x] & 0xFF) != target) continue;
            px[y * W + x] = (byte) c;
            stack.push(new int[]{x + 1, y});
            stack.push(new int[]{x - 1, y});
            stack.push(new int[]{x, y + 1});
            stack.push(new int[]{x, y - 1});
        }
    }

    private boolean inCanvas(double mx, double my) {
        return mx >= cx0 && my >= cy0 && mx < cx0 + W * cell && my < cy0 + H * cell;
    }

    private void apply(double mx, double my, boolean first) {
        int x = (int) ((mx - cx0) / cell);
        int y = (int) ((my - cy0) / cell);
        x = Math.max(0, Math.min(W - 1, x));
        y = Math.max(0, Math.min(H - 1, y));

        boolean erase = tool == 1 || paintButton == 1;
        int c = erase ? Palette.EMPTY : color;

        if (tool == 2) {
            if (first) floodFill(x, y, c);
            return;
        }
        if (lastX < 0) line(x, y, x, y, c);
        else line(lastX, lastY, x, y, c);
        lastX = x;
        lastY = y;
    }

    // ---------- Oyuncular ----------

    private List<PlayerInfo> players() {
        var conn = Minecraft.getInstance().getConnection();
        if (conn == null) return List.of();
        List<PlayerInfo> l = new ArrayList<>(conn.getOnlinePlayers());
        l.sort(Comparator.comparing(DrawScreen::nameOf, String.CASE_INSENSITIVE_ORDER));
        return l;
    }

    private static String nameOf(PlayerInfo i) {
        return i.getProfile().name();
    }

    private int visibleRows() {
        return Math.max(1, (this.height - 28 - skinGridY) / 24);
    }

    // ---------- Fare ----------

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (super.mouseClicked(event, doubleClick)) return true;
        double mx = event.x(), my = event.y();
        int btn = event.button();

        for (int i = 0; i < Palette.COLORS.length; i++) {
            int px0 = 8 + (i % 3) * 16, py0 = 18 + (i / 3) * 16;
            if (mx >= px0 && mx < px0 + 14 && my >= py0 && my < py0 + 14) {
                color = i;
                if (tool == 1) tool = 0;
                updateLabels();
                return true;
            }
        }

        List<PlayerInfo> list = players();
        int start = skinScroll * 4;
        for (int k = 0; k < visibleRows() * 4; k++) {
            int idx = start + k;
            if (idx >= list.size()) break;
            int sx = rightX + (k % 4) * 24, sy = skinGridY + (k / 4) * 24;
            if (mx >= sx && mx < sx + 20 && my >= sy && my < sy + 20) {
                String n = nameOf(list.get(idx));
                stamp = stamp.equals(n) ? "" : n;
                if (!stamp.isEmpty()) targetName = stamp;
                return true;
            }
        }

        if (inCanvas(mx, my)) {
            if (!stamp.isEmpty()) {
                if (btn == 1) {
                    stamp = "";
                    return true;
                }
                pushUndo();
                stampAt(mx, my);
                return true;
            }
            pushUndo();
            painting = true;
            paintButton = btn;
            lastX = -1;
            lastY = -1;
            apply(mx, my, true);
            return true;
        }
        return false;
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dragX, double dragY) {
        if (painting) {
            apply(event.x(), event.y(), false);
            return true;
        }
        return super.mouseDragged(event, dragX, dragY);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        painting = false;
        lastX = -1;
        lastY = -1;
        return super.mouseReleased(event);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double scrollX, double scrollY) {
        if (inCanvas(mx, my)) {
            if (!stamp.isEmpty()) {
                stampScale = Math.max(0, Math.min(SC.length - 1, stampScale + (scrollY > 0 ? 1 : -1)));
                return true;
            }
            size = Math.max(1, Math.min(6, size + (scrollY > 0 ? 1 : -1)));
            updateLabels();
            return true;
        }
        if (mx >= rightX && my >= skinGridY) {
            int maxScroll = Math.max(0, (players().size() + 3) / 4 - visibleRows());
            skinScroll = Math.max(0, Math.min(maxScroll, skinScroll + (scrollY > 0 ? -1 : 1)));
            return true;
        }
        return super.mouseScrolled(mx, my, scrollX, scrollY);
    }

    // ---------- Çizim ----------

    private void txt(GuiGraphicsExtractor g, String s, int x, int y, int argb) {
        g.text(this.font, s, x, y, argb, true);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);

        String top = stamp.isEmpty()
                ? "Çizim Paleti   hedef: " + (targetName.isEmpty() ? "-" : targetName)
                        + "   tekerlek = boyut (" + size + ")   sol tık = çiz   sağ tık = sil"
                : "Damga: " + stamp + "   tekerlek = boyut (" + SC[stampScale] + ")   sol tık = bas   sağ tık = bırak";
        txt(g, top, 8, 6, 0xFFFFFF55);

        // Tuval
        g.fill(cx0 - 2, cy0 - 2, cx0 + W * cell + 2, cy0 + H * cell + 2, 0xFF222222);
        g.fill(cx0, cy0, cx0 + W * cell, cy0 + H * cell, 0xFFFFFFFF);
        for (int y = 0; y < H; y++) {
            int x = 0;
            while (x < W) {
                int c = px[y * W + x] & 0xFF;
                int x2 = x + 1;
                while (x2 < W && (px[y * W + x2] & 0xFF) == c) x2++;
                if (c != Palette.EMPTY) {
                    g.fill(cx0 + x * cell, cy0 + y * cell, cx0 + x2 * cell, cy0 + (y + 1) * cell, Palette.COLORS[c]);
                }
                x = x2;
            }
        }

        // Palet
        for (int i = 0; i < Palette.COLORS.length; i++) {
            int x = 8 + (i % 3) * 16, y = 18 + (i / 3) * 16;
            if (i == color) g.fill(x - 2, y - 2, x + 16, y + 16, 0xFFFFFFFF);
            g.fill(x, y, x + 14, y + 14, Palette.COLORS[i]);
        }

        // Skinler
        txt(g, "Skinler", rightX, skinGridY - 12, 0xFFFFFFFF);
        List<PlayerInfo> list = players();
        int start = skinScroll * 4;
        String hovered = null;
        for (int k = 0; k < visibleRows() * 4; k++) {
            int idx = start + k;
            if (idx >= list.size()) break;
            PlayerInfo info = list.get(idx);
            String n = nameOf(info);
            int sx = rightX + (k % 4) * 24, sy = skinGridY + (k / 4) * 24;
            if (n.equals(stamp)) g.fill(sx - 2, sy - 2, sx + 22, sy + 22, 0xFFFFFF55);
            g.fill(sx - 1, sy - 1, sx + 21, sy + 21, 0xFFEEEEEE);
            Identifier thumbTex = null;
            try {
                thumbTex = info.getSkin().body().texturePath();
            } catch (Throwable ignored) {
                thumbTex = null;
            }
            drawScaled(g, Avatars.sprite(n, thumbTex), sx + 5, sy, 10, 20, 1, 0xFF000000, sx, sy, sx + 20, sy + 20);
            if (mouseX >= sx && mouseX < sx + 20 && mouseY >= sy && mouseY < sy + 20) hovered = n;
        }
        if (!stamp.isEmpty()) {
            byte[] spr = sprite();
            // fare izi (hayalet)
            if (inCanvas(mouseX, mouseY)) {
                double sc = SC[stampScale];
                int w = Math.max(1, (int) Math.round(Avatars.SW * sc)), h = Math.max(1, (int) Math.round(Avatars.SH * sc));
                int gx = (int) ((mouseX - cx0) / cell) - w / 2, gy = (int) ((mouseY - cy0) / cell) - h / 2;
                drawScaled(g, spr, cx0 + gx * cell, cy0 + gy * cell, w, h, cell, 0x99000000,
                        cx0, cy0, cx0 + W * cell, cy0 + H * cell);
            }
            // sağ altta büyük önizleme
            int pw = 44, ph = 82;
            int pxl = cx0 + W * cell - pw - 4, pyt = Math.max(cy0 + 2, cy0 + H * cell - ph - 4);
            g.fill(pxl - 1, pyt - 1, pxl + pw + 1, pyt + ph + 1, 0xFF000000);
            g.fill(pxl, pyt, pxl + pw, pyt + ph, 0xFFF0F0F0);
            txt(g, stamp, pxl + (pw - this.font.width(stamp)) / 2, pyt + 3, 0xFF202020);
            drawScaled(g, spr, pxl + 6, pyt + 15, Avatars.SW, Avatars.SH, 2, 0xFF000000,
                    pxl, pyt, pxl + pw, pyt + ph);
        }
        if (hovered != null) {
            txt(g, hovered, rightX, this.height - 38, 0xFFFFFFFF);
        }
    }

    private byte[] sprite() {
        if (!stamp.equals(curSpriteFor) || curSprite == null) {
            Identifier tex = null;
            for (PlayerInfo info : players()) {
                if (nameOf(info).equals(stamp)) {
                    try {
                        tex = info.getSkin().body().texturePath();
                    } catch (Throwable ignored) {
                        tex = null;
                    }
                    break;
                }
            }
            curSprite = Avatars.sprite(stamp, tex);
            curSpriteFor = stamp;
        }
        return curSprite;
    }

    private String rectSuffix() {
        if (lastRect == null) return "";
        return "|" + lastRect[0] + "|" + lastRect[1] + "|" + lastRect[2] + "|" + lastRect[3];
    }

    private void stampAt(double mx, double my) {
        byte[] spr = sprite();
        double sc = SC[stampScale];
        int w = Math.max(1, (int) Math.round(Avatars.SW * sc)), h = Math.max(1, (int) Math.round(Avatars.SH * sc));
        int x0 = (int) ((mx - cx0) / cell) - w / 2, y0 = (int) ((my - cy0) / cell) - h / 2;
        lastRect = new int[]{x0, y0, w, h};
        for (int yy = 0; yy < h; yy++) {
            for (int xx = 0; xx < w; xx++) {
                int sx = Math.min(Avatars.SW - 1, xx * Avatars.SW / w), sy = Math.min(Avatars.SH - 1, yy * Avatars.SH / h);
                int c = spr[sy * Avatars.SW + sx] & 0xFF;
                if (c != Palette.EMPTY) put(x0 + xx, y0 + yy, c);
            }
        }
    }

    private void drawScaled(GuiGraphicsExtractor g, byte[] spr, int sx0, int sy0, int w, int h, int unit,
                            int alphaMask, int clx0, int cly0, int clx1, int cly1) {
        for (int yy = 0; yy < h; yy++) {
            int y = sy0 + yy * unit;
            if (y < cly0 || y + unit > cly1) continue;
            int xx = 0;
            while (xx < w) {
                int sx = Math.min(Avatars.SW - 1, xx * Avatars.SW / w), sy = Math.min(Avatars.SH - 1, yy * Avatars.SH / h);
                int c = spr[sy * Avatars.SW + sx] & 0xFF;
                int xx2 = xx + 1;
                while (xx2 < w) {
                    int sx2 = Math.min(Avatars.SW - 1, xx2 * Avatars.SW / w);
                    if ((spr[sy * Avatars.SW + sx2] & 0xFF) != c) break;
                    xx2++;
                }
                if (c != Palette.EMPTY) {
                    int xs = Math.max(sx0 + xx * unit, clx0), xe = Math.min(sx0 + xx2 * unit, clx1);
                    if (xs < xe) g.fill(xs, y, xe, y + unit, alphaMask | (Palette.COLORS[c] & 0xFFFFFF));
                }
                xx = xx2;
            }
        }
    }

    private void drawHead(GuiGraphicsExtractor g, PlayerInfo info, int x, int y, int s) {
        Identifier tex = info.getSkin().body().texturePath();
        g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 8f, 8f, s, s, 8, 8, 64, 64);
        g.blit(RenderPipelines.GUI_TEXTURED, tex, x, y, 40f, 8f, s, s, 8, 8, 64, 64);
    }
}
