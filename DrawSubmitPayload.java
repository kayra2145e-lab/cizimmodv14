package com.cizim;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record DrawSubmitPayload(byte[] pixels, String hint, String stamp, int mode)
        implements CustomPacketPayload {

    public static final CustomPacketPayload.Type<DrawSubmitPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("cizim", "draw"));

    public static final StreamCodec<ByteBuf, DrawSubmitPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BYTE_ARRAY, DrawSubmitPayload::pixels,
            ByteBufCodecs.STRING_UTF8, DrawSubmitPayload::hint,
            ByteBufCodecs.STRING_UTF8, DrawSubmitPayload::stamp,
            ByteBufCodecs.VAR_INT, DrawSubmitPayload::mode,
            DrawSubmitPayload::new
    );

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
