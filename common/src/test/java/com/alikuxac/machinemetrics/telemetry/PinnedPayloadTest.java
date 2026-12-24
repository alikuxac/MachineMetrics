package com.alikuxac.machinemetrics.telemetry;

import com.alikuxac.machinemetrics.network.PinnedTargetLimitPayload;
import com.alikuxac.machinemetrics.network.RequestPinnedTelemetryPayload;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;

import java.util.List;

public final class PinnedPayloadTest {
    public static void main(String[] args) {
        var targets = List.of(
                new RequestPinnedTelemetryPayload.Target(new BlockPos(1, 64, 2), Direction.NORTH),
                new RequestPinnedTelemetryPayload.Target(new BlockPos(-5, 70, 8), Direction.UP),
                new RequestPinnedTelemetryPayload.Target(new BlockPos(0, -20, 0), Direction.WEST),
                new RequestPinnedTelemetryPayload.Target(new BlockPos(7, 120, -9), null));
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            var request = new RequestPinnedTelemetryPayload(targets);
            RequestPinnedTelemetryPayload.STREAM_CODEC.encode(buf, request);
            check(RequestPinnedTelemetryPayload.STREAM_CODEC.decode(buf).equals(request),
                    "the packet must preserve all four positions and faces");
            check(!buf.isReadable(), "decoding must consume the complete packet");

            for (int size : new int[]{-1, 5, Integer.MAX_VALUE}) {
                buf.clear();
                buf.writeVarInt(size);
                boolean rejected = false;
                try {
                    RequestPinnedTelemetryPayload.STREAM_CODEC.decode(buf);
                } catch (IllegalArgumentException expected) {
                    rejected = true;
                }
                check(rejected, "invalid packet size must be rejected before reading positions: " + size);
            }
            buf.clear();
            RequestPinnedTelemetryPayload.STREAM_CODEC.encode(buf, new RequestPinnedTelemetryPayload(List.of()));
            check(RequestPinnedTelemetryPayload.STREAM_CODEC.decode(buf).targets().isEmpty(),
                    "an empty snapshot must round-trip for limit negotiation");

            buf.clear();
            PinnedTargetLimitPayload.STREAM_CODEC.encode(buf, new PinnedTargetLimitPayload(2));
            check(PinnedTargetLimitPayload.STREAM_CODEC.decode(buf).limit() == 2,
                    "the server's lower pin limit must reach the client intact");
        } finally {
            buf.release();
        }
        System.out.println("Pinned payload regression checks passed");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
