package com.cizim;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/** İstemci -> sunucu: kendi skin değişimi başarılı oldu mu. */
public record SkinAckPayload(boolean ok) implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<SkinAckPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("cizim", "skinack"));

    public static final StreamCodec<ByteBuf, SkinAckPayload> CODEC = StreamCodec.composite(
            ByteBufCodecs.BOOL, SkinAckPayload::ok,
            SkinAckPayload::new
    );

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
