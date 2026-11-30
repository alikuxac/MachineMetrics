package com.alikuxac.machinemetrics.network;

import com.alikuxac.machinemetrics.telemetry.Watchlist;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

import java.util.ArrayList;
import java.util.List;

public record RequestPinnedTelemetryPayload(List<Target> targets) implements CustomPacketPayload {
    public record Target(BlockPos pos, Direction face) {}
    public static final Type<RequestPinnedTelemetryPayload> TYPE = new Type<>(
            ResourceLocation.fromNamespaceAndPath("machinemetrics", "request_pinned_telemetry"));

    public RequestPinnedTelemetryPayload {
        if (targets.size() > Watchlist.MAX_TARGETS) throw new IllegalArgumentException("Too many pinned targets");
        targets = List.copyOf(targets);
    }

    public static final StreamCodec<FriendlyByteBuf, RequestPinnedTelemetryPayload> STREAM_CODEC = StreamCodec.of(
            (buf, payload) -> {
                buf.writeVarInt(payload.targets.size());
                for (Target target : payload.targets) {
                    buf.writeBlockPos(target.pos());
                    buf.writeByte(target.face() != null ? target.face().get3DDataValue() : -1);
                }
            },
            buf -> {
                int size = buf.readVarInt();
                if (size < 0 || size > Watchlist.MAX_TARGETS) throw new IllegalArgumentException("Invalid watchlist size");
                List<Target> targets = new ArrayList<>(size);
                for (int i = 0; i < size; i++) {
                    BlockPos pos = buf.readBlockPos();
                    byte face = buf.readByte();
                    targets.add(new Target(pos, face >= 0 && face < 6 ? Direction.from3DDataValue(face) : null));
                }
                return new RequestPinnedTelemetryPayload(targets);
            });

    @Override
    public Type<? extends CustomPacketPayload> type() { return TYPE; }
}
