package com.doteuu.dotchat.mc;

import com.doteuu.dotchat.net.Payload;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/** The bytes of a {@link Payload} as Minecraft wants to send them. */
public record RawPayload(byte[] bytes) implements CustomPacketPayload {
    public static final Type<RawPayload> TYPE =
        new Type<>(ResourceLocation.fromNamespaceAndPath(Payload.NAMESPACE, Payload.PATH));
    public static final StreamCodec<FriendlyByteBuf, RawPayload> CODEC =
        StreamCodec.of((buf, payload) -> buf.writeBytes(payload.bytes), buf -> {
            byte[] bytes = new byte[buf.readableBytes()];
            buf.readBytes(bytes);
            return new RawPayload(bytes);
        });

    @Override
    public Type<RawPayload> type() {
        return TYPE;
    }
}
