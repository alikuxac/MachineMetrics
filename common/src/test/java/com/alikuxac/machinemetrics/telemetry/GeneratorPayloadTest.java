package com.alikuxac.machinemetrics.telemetry;

import com.alikuxac.machinemetrics.network.SyncTelemetryPayload;
import io.netty.buffer.Unpooled;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;

public final class GeneratorPayloadTest {
    public static void main(String[] args) throws Exception {
        Class<?> type;
        try {
            type = Class.forName("com.alikuxac.machinemetrics.telemetry.GeneratorData");
        } catch (ClassNotFoundException missing) {
            throw new AssertionError("generator telemetry needs a model that preserves native units", missing);
        }
        Class<?> kindType = Class.forName(type.getName() + "$Kind");
        var constructor = type.getConstructor(kindType, boolean.class, double.class, long.class, long.class, long.class);
        var attach = TelemetryData.class.getMethod("withGeneratorData", type);
        var getter = TelemetryData.class.getMethod("generatorData");
        var buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            for (Object kind : kindType.getEnumConstants()) {
                for (boolean active : new boolean[]{false, true}) {
                    for (long amount : new long[]{-1L, 0L, 123456L, Long.MAX_VALUE}) {
                        double temperature = amount < 0 ? -1 : 1200.25;
                        Object generator = constructor.newInstance(kind, active, temperature, amount, amount, amount);
                        var sample = (TelemetryData) attach.invoke(TelemetryData.empty(), generator);
                        SyncTelemetryPayload.STREAM_CODEC.encode(buf, SyncTelemetryPayload.from(BlockPos.ZERO, sample));
                        var decoded = SyncTelemetryPayload.STREAM_CODEC.decode(buf).toTelemetryData();
                        check(generator.equals(getter.invoke(decoded)), "packet must preserve generator kind, availability and native J/K values");
                        check(!buf.isReadable(), "generator decoder must consume the complete packet");
                        buf.clear();
                    }
                }
            }
            Object generator = constructor.newInstance(kindType.getEnumConstants()[0], true, 900.0, -1L, -1L, -1L);
            var sample = (TelemetryData) attach.invoke(TelemetryData.empty(), generator);
            SyncTelemetryPayload.STREAM_CODEC.encode(buf, SyncTelemetryPayload.from(BlockPos.ZERO, sample, TelemetryData.MASK_ENERGY));
            var denied = SyncTelemetryPayload.STREAM_CODEC.decode(buf).toTelemetryData();
            check(getter.invoke(denied) == null, "server energy policy must suppress generator telemetry");
            buf.clear();
            SyncTelemetryPayload.STREAM_CODEC.encode(buf, SyncTelemetryPayload.from(BlockPos.ZERO, TelemetryData.empty()));
            check(getter.invoke(SyncTelemetryPayload.STREAM_CODEC.decode(buf).toTelemetryData()) == null,
                    "unsupported blocks must omit generator telemetry");
            check(!buf.isReadable(), "absent generator data must leave no extra bytes");
        } finally {
            buf.release();
        }
        System.out.println("Generator payload checks passed");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
