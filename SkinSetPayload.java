package com.cizim;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** Sunucu -> herkes: bir oyuncunun skinini 64x64 palet verisiyle değiştir / eski haline döndür. */
public record SkinSetPayload(String uuid, byte[] pixels, boolean restore) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SkinSetPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("cizim", "skin"));

    public static final StreamCodec<ByteBuf, SkinSetPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, SkinSetPayload::uuid,
            ByteBufCodecs.BYTE_ARRAY, SkinSetPayload::pixels,
            ByteBufCodecs.BOOL, SkinSetPayload::restore,
            SkinSetPayload::new
    );

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
