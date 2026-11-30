package com.alikuxac.machinemetrics.network;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

public record PinnedTargetLimitPayload(int limit) implements CustomPacketPayload {
    public static final Type<PinnedTargetLimitPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath("machinemetrics", "pinned_target_limit"));
    public static final StreamCodec<FriendlyByteBuf, PinnedTargetLimitPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> buf.writeVarInt(payload.limit()),
            buf -> new PinnedTargetLimitPayload(buf.readVarInt()));

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
