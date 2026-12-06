package com.cizim;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

public record OpenDrawPayload() implements CustomPacketPayload {
    public static final CustomPacketPayload.Type<OpenDrawPayload> TYPE =
            new CustomPacketPayload.Type<>(Identifier.fromNamespaceAndPath("cizim", "open"));

    public static final StreamCodec<ByteBuf, OpenDrawPayload> CODEC =
            StreamCodec.unit(new OpenDrawPayload());

    @Override
    public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
        return TYPE;
    }
}
