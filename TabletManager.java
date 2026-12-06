package com.cizim;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;

/** Tablet: sırayla oyuncuların gözünden izle (spectator). Çıkmak için Shift. */
public final class TabletManager {
    private TabletManager() {}

    private static final class St {
        String gm;
        String dim;
        double x, y, z;
        float yaw, pitch;
        int age;
    }

    private static final Map<UUID, St> ACTIVE = new HashMap<>();
    private static final Map<UUID, Integer> INDEX = new HashMap<>();

    public static void use(MinecraftServer s, ServerPlayer sp) {
        if (ACTIVE.containsKey(sp.getUUID())) return;
        List<ServerPlayer> others = new ArrayList<>();
        for (ServerPlayer p : s.getPlayerList().getPlayers()) if (p != sp) others.add(p);
        if (others.isEmpty()) {
            sp.sendSystemMessage(Component.literal("§cİzlenecek başka oyuncu yok."));
            return;
        }
        others.sort(Comparator.comparing(p -> p.getName().getString(), String.CASE_INSENSITIVE_ORDER));
        int i = INDEX.getOrDefault(sp.getUUID(), 0) % others.size();
        INDEX.put(sp.getUUID(), i + 1);
        ServerPlayer target = others.get(i);

        String me = sp.getName().getString(), tn = target.getName().getString();
        if (!me.matches("[A-Za-z0-9_]{1,16}") || !tn.matches("[A-Za-z0-9_]{1,16}")) return;

        St st = new St();
        st.gm = sp.gameMode.getGameModeForPlayer().getName();
        st.dim = FxManager.dimOf(sp);
        st.x = sp.getX();
        st.y = sp.getY();
        st.z = sp.getZ();
        st.yaw = sp.getYRot();
        st.pitch = sp.getXRot();
        ACTIVE.put(sp.getUUID(), st);

        FxManager.exec(s, "gamemode spectator " + me);
        FxManager.exec(s, "spectate " + tn + " " + me);
        FxManager.exec(s, "title " + me + " actionbar {\"text\":\"Tablet: " + tn
                + " izleniyor - çıkmak için Shift\",\"color\":\"aqua\"}");
    }

    public static void tick(MinecraftServer s) {
        if (ACTIVE.isEmpty()) return;
        Iterator<Map.Entry<UUID, St>> it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<UUID, St> e = it.next();
            ServerPlayer owner = s.getPlayerList().getPlayer(e.getKey());
            if (owner == null) continue; // oyuna dönünce geri alınır
            St st = e.getValue();
            st.age++;
            if (st.age > 10 && owner.getCamera() == owner) {
                String me = owner.getName().getString();
                FxManager.exec(s, "gamemode " + st.gm + " " + me);
                FxManager.exec(s, "execute in " + st.dim + " run tp " + me + " " + st.x + " " + st.y + " " + st.z
                        + " " + st.yaw + " " + st.pitch);
                it.remove();
            }
        }
    }
}
