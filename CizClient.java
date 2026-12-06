package com.cizim;

import com.mojang.blaze3d.platform.InputConstants;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;

public class CizClient implements ClientModInitializer {
    private static final KeyMapping.Category CATEGORY =
            KeyMapping.Category.register(Identifier.fromNamespaceAndPath("cizim", "main"));
    private static KeyMapping openKey;

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(OpenDrawPayload.TYPE,
                (payload, context) -> Minecraft.getInstance().gui.setScreen(new DrawScreen()));

        ClientPlayNetworking.registerGlobalReceiver(SkinSetPayload.TYPE, (payload, context) -> {
            boolean ok = SkinSwap.handle(payload);
            var me = Minecraft.getInstance().player;
            // Sadece hedef oyuncunun kendi istemcisi sonucu bildirir
            if (me != null && me.getUUID().toString().equals(payload.uuid()) && !payload.restore()) {
                ClientPlayNetworking.send(new SkinAckPayload(ok));
            }
        });

        // P tuşu: çizim ekranını aç
        openKey = KeyMappingHelper.registerKeyMapping(
                new KeyMapping("key.cizim.open", InputConstants.Type.KEYSYM, InputConstants.KEY_P, CATEGORY));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openKey.consumeClick()) {
                if (client.player != null) client.gui.setScreen(new DrawScreen());
            }
        });
    }
}
