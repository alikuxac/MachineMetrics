package com.alikuxac.machinemetrics.telemetry;

import com.alikuxac.machinemetrics.client.TelemetryHudRenderer;
import com.alikuxac.machinemetrics.compat.vanilla.VanillaRedstoneInspector;
import com.alikuxac.machinemetrics.config.ClientConfig;
import com.alikuxac.machinemetrics.network.SyncTelemetryPayload;
import com.alikuxac.machinemetrics.platform.config.Config;
import io.netty.buffer.Unpooled;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.CrafterBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.ComparatorMode;
import net.neoforged.fml.loading.LoadingModList;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

public final class VanillaRedstoneTest {
    public static void main(String[] args) throws IOException {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), List.of(), Map.of());
        com.alikuxac.machinemetrics.TestBootstrap.init();
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        com.alikuxac.machinemetrics.TestBootstrap.bindStackableItems(Items.STONE);
        try (var translations = VanillaRedstoneTest.class.getResourceAsStream("/assets/machinemetrics/lang/en_us.json")) {
            check(translations != null, "the mod's English translations must be on the test classpath");
            Language.loadFromJson(translations, Language.getInstance().getLanguageData()::put);
        }
        Config.setFactory(() -> mock(Config.Builder.class, call -> {
            if (call.getMethod().getName().startsWith("define")) {
                return new Config.Value<Object>() {
                    private Object value = call.getArgument(1);
                    public Object get() { return value; }
                    public void set(Object value) { this.value = value; }
                };
            }
            if (call.getMethod().getName().equals("build")) return mock(Config.Spec.class);
            return call.getMock();
        }));
        List<String> failures = new ArrayList<>();
        run(failures, "comparator input direction", VanillaRedstoneTest::comparatorReadsContainerOnInputSide);
        run(failures, "comparator zero analog override", VanillaRedstoneTest::zeroAnalogOverridesWeakSignal);
        run(failures, "comparator dust input", VanillaRedstoneTest::comparatorReadsUnconnectedDustPower);
        run(failures, "comparator direct input priority", VanillaRedstoneTest::fullStrengthInputWinsOverFarContainer);
        run(failures, "comparator side control signals", VanillaRedstoneTest::comparatorUsesDirectSideInputs);
        run(failures, "crafter cooldown sampling and sync", VanillaRedstoneTest::crafterCooldownSurvivesSync);
        run(failures, "crafter cooldown delta", VanillaRedstoneTest::cooldownChangesTriggerSync);
        run(failures, "crafter cooldown HUD", VanillaRedstoneTest::cooldownRendersInBothHudModes);
        run(failures, "client cooldown unavailable", VanillaRedstoneTest::clientDoesNotInventCooldown);
        if (!failures.isEmpty()) throw new AssertionError(String.join("\n", failures));
        System.out.println("Vanilla redstone regression checks passed");
    }

    private static Level level() {
        Level level = mock(Level.class);
        when(level.isLoaded(any(BlockPos.class))).thenReturn(true);
        when(level.getBlockState(any(BlockPos.class))).thenReturn(Blocks.AIR.defaultBlockState());
        when(level.registryAccess()).thenReturn(RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        when(level.getControlInputSignal(any(BlockPos.class), any(Direction.class), eq(false))).thenCallRealMethod();
        return level;
    }

    private static BlockState analog(Level level, BlockPos pos, int signal) {
        BlockState state = mock(BlockState.class);
        when(state.hasAnalogOutputSignal()).thenReturn(true);
        when(state.getAnalogOutputSignal(eq(level), eq(pos), any(Direction.class))).thenReturn(signal);
        when(level.getBlockState(pos)).thenReturn(state);
        return state;
    }

    private static void comparatorReadsContainerOnInputSide() {
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            Level level = level();
            analog(level, BlockPos.ZERO.relative(facing), 11);
            RedstoneData data = VanillaRedstoneInspector.sample(level, BlockPos.ZERO,
                    Blocks.COMPARATOR.defaultBlockState().setValue(BlockStateProperties.HORIZONTAL_FACING, facing), null);
            check(data.signalSource() == 11 && data.expectedOutput() == 11,
                    "a container on the actual input side must produce eleven in compare mode: " + facing);
            var subtract = Blocks.COMPARATOR.defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, facing)
                    .setValue(BlockStateProperties.MODE_COMPARATOR, ComparatorMode.SUBTRACT);
            when(level.getBlockState(BlockPos.ZERO.relative(facing.getClockWise())))
                    .thenReturn(Blocks.REDSTONE_WIRE.defaultBlockState().setValue(BlockStateProperties.POWER, 4));
            data = VanillaRedstoneInspector.sample(level, BlockPos.ZERO, subtract, null);
            check(data.expectedOutput() == 7, "subtract mode must subtract side dust from the container input");
        }
    }

    private static void zeroAnalogOverridesWeakSignal() {
        Level level = level();
        BlockPos input = BlockPos.ZERO.north();
        analog(level, input, 0);
        when(level.getSignal(input, Direction.NORTH)).thenReturn(15);
        check(VanillaRedstoneInspector.calculateRearInputSignal(level, BlockPos.ZERO, Direction.NORTH) == 0,
                "an empty analog container must override an indirect weak signal with zero");
    }

    private static void comparatorReadsUnconnectedDustPower() {
        Level level = level();
        when(level.getBlockState(BlockPos.ZERO.north()))
                .thenReturn(Blocks.REDSTONE_WIRE.defaultBlockState().setValue(BlockStateProperties.POWER, 7));
        check(VanillaRedstoneInspector.calculateRearInputSignal(level, BlockPos.ZERO, Direction.NORTH) == 7,
                "input dust power must be read even when its directional weak signal is zero");
    }

    private static void fullStrengthInputWinsOverFarContainer() {
        Level level = level();
        BlockPos input = BlockPos.ZERO.north();
        when(level.getBlockState(input)).thenReturn(Blocks.STONE.defaultBlockState());
        when(level.getSignal(input, Direction.NORTH)).thenReturn(15);
        analog(level, input.north(), 3);
        check(VanillaRedstoneInspector.calculateRearInputSignal(level, BlockPos.ZERO, Direction.NORTH) == 15,
                "a fifteen-strength conductor input must not be replaced by a farther container");
    }

    private static void comparatorUsesDirectSideInputs() {
        Level level = level();
        when(level.getBlockState(BlockPos.ZERO.east()))
                .thenReturn(Blocks.REDSTONE_WIRE.defaultBlockState().setValue(BlockStateProperties.POWER, 9));
        when(level.getBlockState(BlockPos.ZERO.west())).thenReturn(Blocks.STONE.defaultBlockState());
        when(level.getSignal(BlockPos.ZERO.west(), Direction.WEST)).thenReturn(15);
        check(VanillaRedstoneInspector.calculateMaxSideSignal(level, BlockPos.ZERO, Direction.NORTH) == 9,
                "side dust contributes its POWER while an indirectly powered solid block does not control a comparator");
        when(level.getBlockState(BlockPos.ZERO.east())).thenReturn(Blocks.REDSTONE_BLOCK.defaultBlockState());
        check(VanillaRedstoneInspector.calculateMaxSideSignal(level, BlockPos.ZERO, Direction.NORTH) == 15,
                "a redstone block is a full-strength comparator side input");
    }

    private static RedstoneData crafter(Level level, int ticks) {
        BlockState state = Blocks.CRAFTER.defaultBlockState()
                .setValue(BlockStateProperties.CRAFTING, ticks > 0)
                .setValue(BlockStateProperties.TRIGGERED, true);
        CrafterBlockEntity crafter = new CrafterBlockEntity(BlockPos.ZERO, state);
        crafter.setCraftingTicksRemaining(ticks);
        crafter.setSlotState(8, false);
        crafter.setItem(0, new ItemStack(Items.STONE));
        return VanillaRedstoneInspector.sample(level, BlockPos.ZERO, state, crafter);
    }

    private static void crafterCooldownSurvivesSync() {
        Level level = level();
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            int packetSize = -1;
            for (int ticks = -1; ticks <= 6; ticks++) {
                Level sampleLevel = level;
                if (ticks < 0) {
                    sampleLevel = level();
                    when(sampleLevel.isClientSide()).thenReturn(true);
                }
                RedstoneData sampled = crafter(sampleLevel, Math.max(0, ticks));
                check(remaining(sampled) == ticks, "the real crafter cooldown must be sampled: " + ticks);
                check(sampled.isSlotDisabled(8) && sampled.isSlotOccupied(0) && sampled.powered(),
                        "cooldown support must preserve the ninth disabled slot, occupied slot and trigger");
                SyncTelemetryPayload.STREAM_CODEC.encode(buf,
                        SyncTelemetryPayload.from(BlockPos.ZERO, TelemetryData.ofRedstone(sampled)));
                if (packetSize < 0) packetSize = buf.readableBytes();
                check(buf.readableBytes() == packetSize, "cooldown values must stay in the fixed compact crafter packet");
                RedstoneData decoded = SyncTelemetryPayload.STREAM_CODEC.decode(buf).redstoneData();
                check(sampled.equals(decoded) && remaining(decoded) == ticks,
                        "cooldown and slot masks must survive the server payload: " + ticks);
                check(!buf.isReadable(), "decoding must consume the complete crafter packet");
                buf.clear();
            }
        } finally {
            buf.release();
        }
    }

    private static void cooldownChangesTriggerSync() {
        Level level = level();
        TelemetryData previous = TelemetryData.ofRedstone(crafter(level, 4));
        TelemetryData current = TelemetryData.ofRedstone(crafter(level, 3));
        check(current.hasSignificantDelta(previous), "cooldown alone must trigger a server telemetry sync");
        check(current.stateHash() != previous.stateHash(), "cooldown alone must affect the server state hash");
    }

    private static void cooldownRendersInBothHudModes() {
        var sample = TelemetryData.ofRedstone(crafter(level(), 3));
        ClientConfig.AUTO_HIDE_TITLE_WITH_INFO_MODS.set(false);
        ClientConfig.COMPACT_TEMPLATE.set("{name} | {summary}");
        for (boolean compact : new boolean[]{false, true}) {
            ClientConfig.COMPACT_MODE.set(compact);
            String text = TelemetryHudRenderer.buildHudLines("Crafter", sample, null).stream()
                    .map(line -> line.text().getString()).collect(Collectors.joining("\n"));
            check(text.contains("50%") && text.contains("3 / 6"),
                    "normal and compact HUD must show half-completed cooldown and remaining ticks: " + text);
        }
        ClientConfig.COMPACT_MODE.set(false);
    }

    private static void clientDoesNotInventCooldown() {
        Level level = level();
        when(level.isClientSide()).thenReturn(true);
        check(remaining(crafter(level, 3)) == -1,
                "local client NBT cannot authoritatively report the server-only crafter cooldown");
    }

    private static int remaining(RedstoneData data) {
        try {
            return (int) RedstoneData.class.getMethod("craftingTicksRemaining").invoke(data);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("Crafter cooldown must be exposed in redstone telemetry", e);
        }
    }

    private static void run(List<String> failures, String name, Runnable test) {
        try {
            test.run();
        } catch (AssertionError failure) {
            failures.add(name + ": " + failure.getMessage());
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
