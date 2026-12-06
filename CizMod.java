package com.cizim;

import java.util.regex.Matcher;
import java.util.regex.Pattern;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.commands.Commands;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class CizMod implements ModInitializer {
    public static final String MOD_ID = "cizim";
    private static final Pattern ID = Pattern.compile("Çizim #(\\d+)");
    private static final Pattern NAME = Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static MinecraftServer SERVER;
    private static int tickCount = 0;

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.clientboundPlay().register(OpenDrawPayload.TYPE, OpenDrawPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(DrawSubmitPayload.TYPE, DrawSubmitPayload.CODEC);
        PayloadTypeRegistry.clientboundPlay().register(SkinSetPayload.TYPE, SkinSetPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(SkinAckPayload.TYPE, SkinAckPayload.CODEC);

        ServerPlayNetworking.registerGlobalReceiver(SkinAckPayload.TYPE, (payload, context) -> {
            ServerPlayer p = context.player();
            EventLogger.log("SKIN:" + p.getName().getString(), EventLogger.coord(p), "skin değişimi", payload.ok());
            if (!payload.ok()) {
                p.sendSystemMessage(Component.literal("§cSkin değiştirilemedi: bu sürümde skin dokusuna yazılamadı."));
            }
        });
        ServerPlayConnectionEvents.JOIN.register((handler, sender, server) -> SkinManager.syncTo(handler.getPlayer()));

        CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) ->
                dispatcher.register(Commands.literal("ciz").executes(ctx -> {
                    ServerPlayer p = ctx.getSource().getPlayerOrException();
                    ServerPlayNetworking.send(p, new OpenDrawPayload());
                    return 1;
                })));

        ServerPlayNetworking.registerGlobalReceiver(DrawSubmitPayload.TYPE,
                (payload, context) -> handle(context.player(), context.server(), payload));

        ServerLifecycleEvents.SERVER_STARTED.register(server -> {
            SERVER = server;
            FxManager.cleanAll(server);
        });
        ServerLifecycleEvents.SERVER_STOPPING.register(server -> {
            FxManager.cleanAll(server);
            SkinManager.clearAll(server);
        });
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> SERVER = null);
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            FxManager.tick(server);
            SkinManager.tick(server);
            TabletManager.tick(server);
            aimHint(server);
        });

        // Sağ tık: baktığın oyuncuya (yoksa seçili hedefe, yoksa kendine)
        UseItemCallback.EVENT.register((player, level, hand) -> {
            if (!(player instanceof ServerPlayer sp)) return InteractionResult.PASS;
            ItemStack stack = sp.getItemInHand(hand);
            if (drawingId(stack) < 0) return InteractionResult.PASS;
            return useDrawing(sp, stack, null);
        });

        // Sol tık (vur): vurduğun oyuncuya tek seferde uygula
        AttackEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (!(player instanceof ServerPlayer sp) || !(entity instanceof ServerPlayer tp)) {
                return InteractionResult.PASS;
            }
            ItemStack stack = sp.getItemInHand(hand);
            if (drawingId(stack) < 0) return InteractionResult.PASS;
            return useDrawing(sp, stack, tp);
        });
    }

    /** Paraşüt dayanıklılığını 1 azaltır. false: bozuldu ya da eşya yok. */
    public static boolean damageDrawingItem(ServerPlayer p, int id) {
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack st = inv.getItem(i);
            if (drawingId(st) == id) {
                int dmg = st.getDamageValue() + 1;
                if (dmg >= st.getMaxDamage()) {
                    st.shrink(1);
                    return false;
                }
                st.setDamageValue(dmg);
                return true;
            }
        }
        return false;
    }

    static int drawingId(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return -1;
        Matcher m = ID.matcher(stack.getHoverName().getString());
        return m.find() ? Integer.parseInt(m.group(1)) : -1;
    }

    private static InteractionResult useDrawing(ServerPlayer sp, ItemStack stack, ServerPlayer explicit) {
        if (SERVER == null) return InteractionResult.PASS;
        Drawing d = Drawings.get(drawingId(stack));
        if (d == null) {
            sp.sendSystemMessage(Component.literal("§cBu çizim sunucu yeniden başlayınca silinmiş."));
            return InteractionResult.SUCCESS;
        }

        if (d.kind() == Kind.TABLET) {
            if (explicit != null) return InteractionResult.PASS;
            TabletManager.use(SERVER, sp);
            return InteractionResult.SUCCESS;
        }
        if (d.kind() == Kind.ORBITAL) {
            if (explicit != null) return InteractionResult.PASS;
            double[] hit = lookHit(sp, 150);
            if (hit == null) {
                sp.sendSystemMessage(Component.literal("§cBir yere bak (en fazla 150 blok)."));
                return InteractionResult.SUCCESS;
            }
            FxManager.orbital(SERVER, sp, hit[0], hit[1], hit[2]);
            stack.shrink(1);
            SERVER.getPlayerList().broadcastSystemMessage(
                    Component.literal("§6" + sp.getName().getString() + " §7→ §cOrbital Strike §7ateşlendi!"), false);
            return InteractionResult.SUCCESS;
        }
        if (d.kind() == Kind.PARACHUTE) {
            if (explicit != null) return InteractionResult.PASS;
            if (FxManager.closeParachute(SERVER, sp.getUUID())) {
                sp.sendSystemMessage(Component.literal("§7Paraşüt kapandı."));
                return InteractionResult.SUCCESS;
            }
            FxManager.pendingDrawingId = drawingId(stack);
            if (!FxManager.start(SERVER, sp, sp, d)) {
                sp.sendSystemMessage(Component.literal("§cŞu an çok fazla efekt aktif, biraz bekle."));
                return InteractionResult.SUCCESS;
            }
            sp.sendSystemMessage(Component.literal("§aParaşüt açıldı §7(kalan: "
                    + (stack.getMaxDamage() - stack.getDamageValue()) + " sn havada). Kapatmak için tekrar sağ tıkla."));
            return InteractionResult.SUCCESS;
        }

        ServerPlayer target = explicit;
        if (target == null && !sp.isShiftKeyDown()) target = findAimed(sp, SERVER);
        if (target == null && !sp.isShiftKeyDown() && !d.preTarget().isEmpty() && NAME.matcher(d.preTarget()).matches()) {
            target = SERVER.getPlayerList().getPlayerByName(d.preTarget());
        }
        if (target == null) target = sp;

        if (!FxManager.start(SERVER, sp, target, d)) {
            sp.sendSystemMessage(Component.literal("§cŞu an çok fazla efekt aktif, biraz bekle."));
            return InteractionResult.SUCCESS;
        }
        stack.shrink(1);
        SERVER.getPlayerList().broadcastSystemMessage(
                Component.literal("§6" + sp.getName().getString() + " §7→ §e" + d.kind().label
                        + (FxManager.lastNote.isEmpty() ? "" : " (" + FxManager.lastNote + ")")
                        + " §7→ §f" + target.getName().getString()),
                false);
        return InteractionResult.SUCCESS;
    }

    /** Elinde çizim eşyası olan oyuncuya, bir oyuncuya bakıyorsa hedef göstergesi. */
    private static void aimHint(MinecraftServer server) {
        if (++tickCount % 4 != 0) return;
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (drawingId(sp.getMainHandItem()) < 0) continue;
            ServerPlayer t = findAimed(sp, server);
            String me = sp.getName().getString();
            if (t == null || !NAME.matcher(me).matches() || !NAME.matcher(t.getName().getString()).matches()) continue;
            FxManager.exec(server, "title " + me + " actionbar {\"text\":\"[ Hedef: "
                    + t.getName().getString() + " ]\",\"color\":\"red\"}");
        }
    }

    /** Bakılan oyuncuyu bulur (yaklaşık 15 derece koni, 40 blok). */
    /** Baktığın ilk dolu bloğun koordinatı (yoksa null). */
    private static double[] lookHit(ServerPlayer sp, double max) {
        double yaw = Math.toRadians(sp.getYRot());
        double pitch = Math.toRadians(sp.getXRot());
        double lx = -Math.sin(yaw) * Math.cos(pitch);
        double ly = -Math.sin(pitch);
        double lz = Math.cos(yaw) * Math.cos(pitch);
        double x = sp.getX(), y = sp.getEyeY(), z = sp.getZ();
        var level = sp.level();
        for (double d = 1.0; d <= max; d += 0.5) {
            double px = x + lx * d, py = y + ly * d, pz = z + lz * d;
            if (!level.getBlockState(net.minecraft.core.BlockPos.containing(px, py, pz)).isAir()) {
                return new double[]{px, py, pz};
            }
        }
        return null;
    }

    private static ServerPlayer findAimed(ServerPlayer sp, MinecraftServer server) {
        double yaw = Math.toRadians(sp.getYRot());
        double pitch = Math.toRadians(sp.getXRot());
        double lx = -Math.sin(yaw) * Math.cos(pitch);
        double ly = -Math.sin(pitch);
        double lz = Math.cos(yaw) * Math.cos(pitch);
        double ex = sp.getX(), ey = sp.getEyeY(), ez = sp.getZ();

        ServerPlayer best = null;
        double bestDist = 40.0;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            if (p == sp || p.level() != sp.level()) continue;
            double dx = p.getX() - ex, dy = p.getY() + 0.9 - ey, dz = p.getZ() - ez;
            double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (dist < 0.5 || dist > bestDist) continue;
            double dot = (dx * lx + dy * ly + dz * lz) / dist;
            if (dot > 0.96) {
                best = p;
                bestDist = dist;
            }
        }
        return best;
    }

    private static void handle(ServerPlayer player, MinecraftServer server, DrawSubmitPayload p) {
        byte[] px = p.pixels();
        if (px == null || px.length != Palette.W * Palette.H) return;

        String hint = p.hint() == null ? "" : p.hint().trim();
        if (hint.length() > 100) hint = hint.substring(0, 100);
        String rawStamp = p.stamp() == null ? "" : p.stamp().trim();
        String[] stampParts = rawStamp.split("\\|");
        String pre = stampParts.length > 0 ? stampParts[0].trim() : "";
        int[] rect = null;
        if (stampParts.length >= 5) {
            try {
                rect = new int[]{Integer.parseInt(stampParts[1].trim()), Integer.parseInt(stampParts[2].trim()),
                        Integer.parseInt(stampParts[3].trim()), Integer.parseInt(stampParts[4].trim())};
            } catch (NumberFormatException ignored) {
                rect = null;
            }
        }
        if (!NAME.matcher(pre).matches()) pre = "";
        if (pre.isEmpty()) {
            // İpucunda oyuncu adı geçiyorsa hedef o olur ("uçan ev goktugv")
            String nh = ItemResolver.normalize(hint);
            for (ServerPlayer op : server.getPlayerList().getPlayers()) {
                String nm = op.getName().getString();
                if (NAME.matcher(nm).matches() && nh.contains(nm.toLowerCase(java.util.Locale.ROOT))) {
                    pre = nm;
                    break;
                }
            }
        }
        int mode = Math.max(0, Math.min(Kind.values().length + 1, p.mode()));

        String playerName = player.getName().getString();
        double[] pos = EventLogger.coord(player);

        int[] counts = new int[Palette.COLORS.length];
        int filled = 0;
        for (byte b : px) {
            int i = b & 0xFF;
            if (i < Palette.COLORS.length) {
                counts[i]++;
                filled++;
            }
        }
        if (filled == 0) {
            player.sendSystemMessage(Component.literal("§cBoş çizim, önce bir şey çiz."));
            EventLogger.log("D-:" + playerName, pos, "boş çizim", false);
            return;
        }

        EventLogger.saveDrawing(playerName, px);

        // Büyülü eşya: "elmas kılıç keskinlik 5 alev 2"
        if ((mode == 0 || mode == 1) && GiveParser.hasEnchants(hint)) {
            String cmd = GiveParser.build(playerName, hint);
            if (cmd != null) {
                FxManager.exec(server, cmd);
                server.getPlayerList().broadcastSystemMessage(
                        Component.literal("§6" + playerName + " §7büyülü eşya çizdi: §f" + hint), false);
                EventLogger.log("D-:" + playerName, pos, "büyülü eşya:" + hint, true);
                return;
            }
        }

        // Eşya adı yazıldıysa direkt eşya ver
        if (mode == 0 || mode == 1) {
            Item item = ItemResolver.fromHint(Kind.stripPermanent(hint));
            boolean keyword = mode == 0 && Kind.classify(Kind.stripPermanent(hint)) != null;
            if (mode == 1 && item == null) {
                int best = 0;
                for (int i = 1; i < counts.length; i++) if (counts[i] > counts[best]) best = i;
                item = ItemResolver.byId(Palette.WOOL[best]);
            }
            if (item != null && !keyword) {
                giveItem(player, server, item, hint);
                EventLogger.log("D-:" + playerName, pos, "eşya:" + hint, true);
                return;
            }
        }

        Kind kind;
        String effHint = hint;
        if (mode >= 2) {
            kind = Kind.values()[mode - 2];
        } else {
            String core = Kind.stripPermanent(hint);
            kind = Kind.classify(core);
            if (kind == null) {
                if (core.isEmpty()) {
                    // İpucu yok: çizimin renklerine bakıp tanı
                    Recognizer.Rec r = Recognizer.classify(px);
                    kind = r.kind();
                    effHint = r.hint() + (Kind.permanent(hint) ? " kalici" : "");
                } else {
                    kind = Kind.CHAOS; // ne yazarsan yaz bir şey olur
                }
            }
        }

        if (kind == Kind.BUFF && BuffParser.count(hint) == 0) {
            player.sendSystemMessage(Component.literal("§cEfekt adı yaz: hız, güç, zıplama, görünmez, yenilenme, direnç, gece ... (örn: hız 3 60)"));
            EventLogger.log("D-:" + playerName, pos, "efekt bulunamadı", false);
            return;
        }

        int id = Drawings.add(new Drawing(px.clone(), effHint, kind, pre, playerName, rect));
        EventLogger.log("D" + id + ":" + playerName, pos, kind.label, true);

        ItemStack wand = new ItemStack(kind.base);
        wand.set(DataComponents.CUSTOM_NAME, Component.literal("§dÇizim #" + id + " §7- §e" + kind.label));
        if (kind == Kind.ORBITAL) {
            wand.set(DataComponents.MAX_STACK_SIZE, 1);
            wand.set(DataComponents.MAX_DAMAGE, 1);
            wand.set(DataComponents.DAMAGE, 0);
        }
        if (kind == Kind.PARACHUTE) {
            wand.set(DataComponents.MAX_STACK_SIZE, 1);
            wand.set(DataComponents.MAX_DAMAGE, 120);
            wand.set(DataComponents.DAMAGE, 0);
        }
        if (CizMod.class.getResource("/assets/cizim/textures/item/" + kind.key + ".png") != null) {
            wand.set(DataComponents.ITEM_MODEL, Identifier.fromNamespaceAndPath(MOD_ID, kind.key));
        }
        if (!player.getInventory().add(wand)) player.drop(wand, false);

        player.sendSystemMessage(Component.literal("§a" + kind.label + " eşyan envanterde! §7Birine bakıp vur (sol tık) ya da sağ tıkla"
                + (pre.isEmpty() ? " (kimse yoksa kendine)." : " (kimse yoksa " + pre + ").")));
    }

    private static void giveItem(ServerPlayer player, MinecraftServer server, Item item, String hint) {
        ItemStack stack = new ItemStack(item);
        if (!hint.isEmpty()) stack.set(DataComponents.CUSTOM_NAME, Component.literal("§e" + hint));
        if (!player.getInventory().add(stack)) player.drop(stack, false);
        server.getPlayerList().broadcastSystemMessage(
                Component.literal("§6" + player.getName().getString() + " §7bir eşya çizdi: §f" + hint), false);
    }
}
