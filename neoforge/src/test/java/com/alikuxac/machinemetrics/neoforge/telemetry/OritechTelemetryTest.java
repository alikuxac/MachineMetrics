package com.alikuxac.machinemetrics.neoforge.telemetry;

import com.alikuxac.machinemetrics.TestBootstrap;
import com.alikuxac.machinemetrics.compat.CompatRegistry;
import com.alikuxac.machinemetrics.config.ServerConfig;
import com.alikuxac.machinemetrics.platform.config.Config;
import com.alikuxac.machinemetrics.platform.storage.EnergyStorage;
import com.alikuxac.machinemetrics.platform.storage.FluidStorage;
import com.alikuxac.machinemetrics.platform.storage.ItemStorage;
import com.alikuxac.machinemetrics.platform.storage.StorageAccess;
import net.minecraft.SharedConstants;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.when;

/** Exercises the real sampler routing with the public API shape of Oritech 2.x. */
public final class OritechTelemetryTest {
    public static void main(String[] args) {
        TestBootstrap.init();
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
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

        ServerLevel server = mock(ServerLevel.class);
        ClientLevel client = mock(ClientLevel.class);
        when(server.isLoaded(any(BlockPos.class))).thenReturn(true);
        when(client.isLoaded(any(BlockPos.class))).thenReturn(true);
        when(client.isClientSide()).thenReturn(true);
        when(server.getBlockState(any(BlockPos.class))).thenReturn(Blocks.FURNACE.defaultBlockState());
        when(client.getBlockState(any(BlockPos.class))).thenReturn(Blocks.FURNACE.defaultBlockState());
        Minecraft minecraft = mock(Minecraft.class);
        TestBootstrap.installClient(minecraft);
        minecraft.level = client;

        BlockPos machinePos = new BlockPos(100, 64, 0);
        BlockPos addonPos = machinePos.east();
        BlockPos batteryPos = machinePos.east(2);
        BlockPos generatorPos = machinePos.east(3);
        Machine machine = new Machine(machinePos);
        Addon addon = new Addon(addonPos, machinePos);
        when(server.getBlockEntity(machinePos)).thenReturn(machine);
        when(server.getBlockEntity(addonPos)).thenReturn(addon);
        when(server.getBlockEntity(batteryPos)).thenReturn(new PassiveStorage(batteryPos));
        when(server.getBlockEntity(generatorPos)).thenReturn(new PassiveStorage(generatorPos));
        when(client.getBlockEntity(machinePos)).thenReturn(machine);
        when(client.getBlockEntity(addonPos)).thenReturn(addon);

        int[] clientEnergyLookups = {0};
        StorageAccess.setLookup(new StorageAccess.Lookup() {
            public ItemStorage item(Level level, BlockPos pos, Direction side) { return null; }
            public FluidStorage fluid(Level level, BlockPos pos, Direction side) { return null; }
            public EnergyStorage energy(Level level, BlockPos pos, Direction side) {
                if (level.isClientSide()) {
                    clientEnergyLookups[0]++;
                    throw new AssertionError("client must not probe Oritech energy capabilities");
                }
                if (pos.equals(addonPos)) throw new ClassCastException("unlinked Oritech addon");
                if ((pos.equals(batteryPos) || pos.equals(generatorPos)) && side == Direction.DOWN) {
                    return new EnergyStorage() {
                        public int getEnergyStored() { return 12345; }
                        public int getMaxEnergyStored() { return 80000; }
                    };
                }
                return null;
            }
        });

        try (var registry = mockStatic(CompatRegistry.class, CALLS_REAL_METHODS)) {
            registry.when(() -> CompatRegistry.namespaceOf(server, machinePos)).thenReturn("oritech");
            registry.when(() -> CompatRegistry.namespaceOf(server, addonPos)).thenReturn("oritech");
            registry.when(() -> CompatRegistry.namespaceOf(server, batteryPos)).thenReturn("oritech");
            registry.when(() -> CompatRegistry.namespaceOf(server, generatorPos)).thenReturn("oritech");
            registry.when(() -> CompatRegistry.namespaceOf(client, machinePos)).thenReturn("oritech");
            registry.when(() -> CompatRegistry.namespaceOf(client, addonPos)).thenReturn("oritech");

            var direct = ServerTelemetrySampler.sampleTargetBlock(server, machinePos);
            check(direct.hasEnergy() && direct.resourceSnapshot().energy() == 4000,
                    "server machines must read Oritech's long energy API");
            check(direct.recipeData() != null && direct.recipeData().progress() == 25
                            && direct.recipeData().maxProgress() == 50,
                    "server recipes must read ProgressStorage and speed-adjusted duration");

            var linked = ServerTelemetrySampler.sampleTargetBlock(server, addonPos);
            check(linked.hasEnergy() && linked.resourceSnapshot().energy() == 4000
                            && linked.recipeData() != null,
                    "addons must sample their loaded controller despite a broken capability backend");
            when(server.isLoaded(machinePos)).thenReturn(false);
            check(ServerTelemetrySampler.sampleTargetBlock(server, addonPos).isEmpty(),
                    "unloaded addon controllers must remain unavailable");
            when(server.isLoaded(machinePos)).thenReturn(true);

            for (BlockPos pos : new BlockPos[]{batteryPos, generatorPos}) {
                var fallback = ServerTelemetrySampler.sampleTargetBlock(server, pos);
                check(fallback.hasEnergy() && fallback.resourceSnapshot().energy() == 12345,
                        "batteries and passive generators must retain standard capability fallback");
            }

            ServerConfig.ALLOW_ENERGY.set(false);
            check(!ServerTelemetrySampler.sampleTargetBlock(server, machinePos).hasEnergy(),
                    "Oritech must respect the server energy permission");
            ServerConfig.ALLOW_ENERGY.set(true);

            int readsBeforeClient = machine.energyReads;
            for (BlockPos pos : new BlockPos[]{machinePos, addonPos}) {
                var local = NeoForgeTelemetrySampler.sampleTargetBlock(pos, null);
                check(!local.hasEnergy() && local.resourceSnapshot().energy() == -1L,
                        "client-only sampling must omit unsynchronized energy");
                check(local.recipeData() != null && local.recipeData().active()
                                && local.recipeData().maxProgress() == 0,
                        "client-only sampling must retain activity without inventing recipe duration");
            }
            check(machine.energyReads == readsBeforeClient && clientEnergyLookups[0] == 0,
                    "client routing must never reach GUI-only energy or addon capability backends");
        }
        System.out.println("Oritech client/server sampler checks passed");
    }

    public static final class Machine extends BlockEntity {
        public final ProgressStorage progress = new ProgressStorage();
        private int energyReads;

        Machine(BlockPos pos) { super(BlockEntityType.FURNACE, pos, Blocks.FURNACE.defaultBlockState()); }
        public boolean isActivelyWorking() { return true; }
        public Energy getEnergyStorage() { energyReads++; return new Energy(); }
        public int getRecipeDuration() { return 100; }
        public float getSpeedMultiplier() { return 0.5f; }
    }

    public static final class ProgressStorage {
        public int get() { return 25; }
    }

    public static final class Energy {
        public long getAmountAsLong() { return 4000; }
        public long getCapacityAsLong() { return 8000; }
    }

    public static final class Addon extends BlockEntity {
        private final BlockPos controller;
        Addon(BlockPos pos, BlockPos controller) {
            super(BlockEntityType.FURNACE, pos, Blocks.FURNACE.defaultBlockState());
            this.controller = controller;
        }
        public BlockPos getControllerPos() { return controller; }
        private Object getCachedController() { throw new AssertionError("unsafe addon accessor"); }
    }

    private static final class PassiveStorage extends BlockEntity {
        PassiveStorage(BlockPos pos) { super(BlockEntityType.FURNACE, pos, Blocks.FURNACE.defaultBlockState()); }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
