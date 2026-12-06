package com.cizim;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Skin değişimlerini yönetir: süreli ya da ölene kadar kalıcı. */
public final class SkinManager {
    private SkinManager() {}

    private static final int DEFAULT_TICKS = 1800; // 90 sn

    private static final class Entry {
        byte[] skin;
        int ticks; // -1 = ölene kadar
    }

    private static final Map<UUID, Entry> ACTIVE = new HashMap<>();

    private static void sendTo(ServerPlayer p, SkinSetPayload payload) {
        if (ServerPlayNetworking.canSend(p, SkinSetPayload.TYPE)) {
            ServerPlayNetworking.send(p, payload);
        }
    }

    private static void broadcast(MinecraftServer s, SkinSetPayload payload) {
        for (ServerPlayer p : s.getPlayerList().getPlayers()) sendTo(p, payload);
    }

    public static boolean apply(MinecraftServer s, ServerPlayer target, Drawing d, boolean permanent) {
        byte[] skin = SkinMaker.make(d.px(), d.rect());
        if (skin == null) return false;
        Entry e = new Entry();
        e.skin = skin;
        e.ticks = permanent ? -1 : DEFAULT_TICKS;
        ACTIVE.put(target.getUUID(), e);
        broadcast(s, new SkinSetPayload(target.getUUID().toString(), skin, false));
        target.sendSystemMessage(Component.literal(permanent
                ? "§dSkinin değişti, ölene kadar böyle kalacak."
                : "§dSkinin değişti, 90 saniye sürecek."));
        return true;
    }

    private static void restore(MinecraftServer s, UUID id) {
        ACTIVE.remove(id);
        broadcast(s, new SkinSetPayload(id.toString(), new byte[0], true));
    }

    public static void tick(MinecraftServer s) {
        if (ACTIVE.isEmpty()) return;
        Iterator<Map.Entry<UUID, Entry>> it = ACTIVE.entrySet().iterator();
        java.util.List<UUID> toRestore = new java.util.ArrayList<>();
        while (it.hasNext()) {
            Map.Entry<UUID, Entry> me = it.next();
            ServerPlayer p = s.getPlayerList().getPlayer(me.getKey());
            Entry e = me.getValue();
            if (p == null) {
                it.remove();
                continue;
            }
            if (!p.isAlive()) {
                toRestore.add(me.getKey());
                continue;
            }
            if (e.ticks > 0 && --e.ticks == 0) toRestore.add(me.getKey());
        }
        for (UUID id : toRestore) restore(s, id);
    }

    /** Sonradan giren oyuncu, süren skin değişimlerini de görsün. */
    public static void syncTo(ServerPlayer joiner) {
        for (Map.Entry<UUID, Entry> me : ACTIVE.entrySet()) {
            sendTo(joiner, new SkinSetPayload(me.getKey().toString(), me.getValue().skin, false));
        }
    }

    public static void clearAll(MinecraftServer s) {
        for (UUID id : new java.util.ArrayList<>(ACTIVE.keySet())) restore(s, id);
    }
}
