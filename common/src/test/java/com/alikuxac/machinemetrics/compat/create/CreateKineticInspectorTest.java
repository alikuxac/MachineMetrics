package com.alikuxac.machinemetrics.compat.create;

import com.alikuxac.machinemetrics.client.TelemetryHudRenderer;
import com.alikuxac.machinemetrics.config.ClientConfig;
import com.alikuxac.machinemetrics.platform.config.Config;
import com.alikuxac.machinemetrics.telemetry.TelemetryData;
import com.simibubi.create.content.kinetics.base.KineticBlockEntity;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.Level;
import net.neoforged.fml.loading.LoadingModList;
import org.mockito.MockMakers;

import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.withSettings;

public final class CreateKineticInspectorTest {
    public static void main(String[] args) {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Level level = mock(Level.class, withSettings().mockMaker(MockMakers.SUBCLASS));
        KineticBlockEntity shaft = new KineticBlockEntity(new BlockPos(1, 64, 0), 32, 0, 0);
        KineticBlockEntity consumer = new KineticBlockEntity(new BlockPos(2, 64, 0), 32, 8, 0);
        KineticBlockEntity generator = new KineticBlockEntity(new BlockPos(3, 64, 0), 32, 0, 128);
        KineticBlockEntity otherNetwork = new KineticBlockEntity(new BlockPos(4, 64, 0), -16, 4, 0);
        List<KineticBlockEntity> members = List.of(shaft, consumer, generator);

        for (KineticBlockEntity member : members) {
            when(level.getBlockEntity(member.getBlockPos())).thenReturn(member);
            member.updateFromNetwork(8192, 2048, 3);
            assertTotals(level, member, 8192, 2048, 6144);
        }
        when(level.getBlockEntity(otherNetwork.getBlockPos())).thenReturn(otherNetwork);
        otherNetwork.updateFromNetwork(4096, 1024, 2);
        assertTotals(level, otherNetwork, 4096, 1024, 3072);
        assertTotals(level, shaft, 8192, 2048, 6144);
        check(inspect(level, consumer).blockStress() == 256, "local impact must stay separate from network stress");
        check(inspect(level, generator).blockCapacity() == 4096, "local generation must stay separate from network capacity");
        check(inspect(level, otherNetwork).direction() == CreateKineticInspector.RotationDirection.COUNTER_CLOCKWISE,
                "network reads must preserve rotation direction");

        consumer.updateFromNetwork(8192, 0, 3);
        assertTotals(level, consumer, 8192, 0, 8192);
        generator.updateFromNetwork(0, 0, 1);
        assertTotals(level, generator, 0, 0, 0);

        // A merged network includes multiple generators and consumers.
        for (KineticBlockEntity member : members) {
            member.updateFromNetwork(16384, 6144, 5);
            assertTotals(level, member, 16384, 6144, 10240);
        }
        shaft.updateFromNetwork(8192, 8192, 3);
        assertTotals(level, shaft, 8192, 8192, 0);
        shaft.updateFromNetwork(8192, 12288, 3);
        assertTotals(level, shaft, 8192, 12288, 0);
        var overloaded = inspect(level, shaft);
        check(overloaded.speed() == 0 && overloaded.isOverstressed(),
                "a stopped, overstressed shaft must retain the network totals");

        // Detaching and reconnecting must use the latest totals, not cached samples.
        shaft.updateFromNetwork(0, 0, 0);
        assertTotals(level, shaft, 0, 0, 0);
        shaft.updateFromNetwork(4096, 1024, 2);
        assertTotals(level, shaft, 4096, 1024, 3072);

        KineticBlockEntity shadowed = new ShadowedBlockEntity();
        when(level.getBlockEntity(shadowed.getBlockPos())).thenReturn(shadowed);
        shadowed.updateFromNetwork(8192, 2048, 3);
        assertTotals(level, shadowed, 8192, 2048, 6144);
        for (KineticBlockEntity member : List.of(shaft, consumer, generator, otherNetwork, shadowed)) {
            check(member.networkLookups == 0, "inspection must not create or recalculate Create networks");
        }
        check(CreateKineticInspector.inspectKinetic(null, BlockPos.ZERO).isEmpty(), "a missing level must be safe");
        check(CreateKineticInspector.inspectKinetic(level, BlockPos.ZERO).isEmpty(), "a missing block must be safe");
        checkHud();
        System.out.println("Create network SU regression checks passed");
    }

    private static void checkHud() {
        Locale.setDefault(Locale.US);
        Config.setFactory(() -> mock(Config.Builder.class, call -> {
            if (call.getMethod().getName().startsWith("define")) {
                return new Config.Value<Object>() {
                    private Object value = call.getArgument(1);
                    @Override public Object get() { return value; }
                    @Override public void set(Object value) { this.value = value; }
                };
            }
            if (call.getMethod().getName().equals("build")) return mock(Config.Spec.class);
            return call.getMock();
        }));
        check(hud(8192, 2048).stream().anyMatch(s -> s.contains("2.0k / 8.2k") && s.contains("25%")),
                "HUD must show used / total network SU and load percentage");
        check(hud(8192, 2048).stream().anyMatch(s -> s.contains("+6.1k")),
                "HUD must show remaining network SU");
        var zeroCapacity = hud(0, 256);
        check(zeroCapacity.stream().anyMatch(s -> s.contains("256 / 0") && !s.contains("%")),
                "zero capacity must retain used / total without dividing by zero");
        check(zeroCapacity.stream().anyMatch(s -> s.startsWith("machinemetrics.metrics.headroom: 0")),
                "zero capacity must still show zero headroom");
        check(hud(8192, 12288).stream().anyMatch(s -> s.startsWith("machinemetrics.metrics.headroom: 0")),
                "overstressed network headroom must be zero");
        ClientConfig.SHOW_NETWORK_STRESS.set(false);
        ClientConfig.SHOW_HEADROOM.set(false);
        check(hud(8192, 2048).stream().noneMatch(s -> s.startsWith("machinemetrics.metrics.network:")
                        || s.startsWith("machinemetrics.metrics.headroom:")),
                "network and headroom visibility settings must be respected");
    }

    private static List<String> hud(float capacity, float stress) {
        var data = new TelemetryData(0, false, 0, false, 0, false, 0, false, "", 0, 0,
                0, stress, capacity, 0, true, CreateKineticInspector.RotationDirection.STATIONARY,
                TelemetryData.BottleneckState.IDLE, null, null, null);
        return TelemetryHudRenderer.buildHudLines("Shaft", data).stream().map(line -> line.text().getString()).toList();
    }

    private static CreateKineticInspector.KineticData inspect(Level level, KineticBlockEntity member) {
        return CreateKineticInspector.inspectKinetic(level, member.getBlockPos()).orElseThrow(
                () -> new AssertionError("kinetic telemetry must be available for " + member.getBlockPos()));
    }

    private static void assertTotals(Level level, KineticBlockEntity member, float capacity, float stress, float headroom) {
        for (Direction face : Direction.values()) {
            var data = CreateKineticInspector.inspectKinetic(level, member.getBlockPos(), face).orElseThrow();
            check(data.capacity() == capacity, "network capacity must be " + capacity + ", got " + data.capacity());
            check(data.stress() == stress, "network stress must be " + stress + ", got " + data.stress());
            check(data.headroom() == headroom, "remaining network capacity must be " + headroom);
        }
    }

    private static final class ShadowedBlockEntity extends KineticBlockEntity {
        private float capacity = 99;
        private float stress = 88;

        private ShadowedBlockEntity() {
            super(new BlockPos(5, 64, 0), 32, 0, 0);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
