package com.alikuxac.machinemetrics.telemetry;

import com.alikuxac.machinemetrics.compat.CompatRegistry;
import com.alikuxac.machinemetrics.compat.GenericCompatInspector;
import com.alikuxac.machinemetrics.compat.ae2.AE2NetworkInspector;
import com.alikuxac.machinemetrics.compat.create.CreateKineticInspector;
import com.alikuxac.machinemetrics.compat.mekanism.MekanismChemicalInspector;
import com.alikuxac.machinemetrics.compat.mekanism.MekanismGeneratorsInspector;
import com.alikuxac.machinemetrics.compat.mekanism.MekanismHeatInspector;
import com.alikuxac.machinemetrics.compat.mekanism.MekanismTransporterInspector;
import com.alikuxac.machinemetrics.compat.oritech.OritechInspector;
import com.alikuxac.machinemetrics.compat.storage.DrawerStorageAdapter;
import com.alikuxac.machinemetrics.compat.storage.SophisticatedStorageAdapter;
import com.alikuxac.machinemetrics.compat.vanilla.VanillaRedstoneInspector;
import com.alikuxac.machinemetrics.config.ServerConfig;
import com.alikuxac.machinemetrics.platform.storage.EnergyStorage;
import com.alikuxac.machinemetrics.platform.storage.FluidStorage;
import com.alikuxac.machinemetrics.platform.storage.ItemStorage;
import com.alikuxac.machinemetrics.platform.storage.StorageAccess;
import com.alikuxac.machinemetrics.storage.BlockCapacityReader;
import com.alikuxac.machinemetrics.storage.BlockCapacityReader.StorageCapacity;
import it.unimi.dsi.fastutil.ints.IntArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Arrays;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

public abstract class AbstractTelemetrySampler {

    protected abstract ItemStorage lookupItemStorage(Level level, BlockPos pos, Direction side);

    protected abstract FluidStorage lookupFluidStorage(Level level, BlockPos pos, Direction side);

    protected abstract EnergyStorage lookupEnergyStorage(Level level, BlockPos pos, Direction side);

    private static final Map<SampleKey, SampleHistory> CACHE = new ConcurrentHashMap<>();
    private static final Map<BlockPos, Long> INERT_BLOCK_CACHE = new ConcurrentHashMap<>();
    private static final long CLEANUP_EXPIRE_MS = 10000L;
    private static final long CLEANUP_INTERVAL_MS = 1000L;
    private static final long INERT_EXPIRE_MS = 5000L;
    private static volatile long lastCleanupMs = 0L;
    private static final Direction[] SIDES_TO_QUERY = {
            Direction.UP, Direction.DOWN, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST
    };

    private static final String WAYSTONE_NAMESPACE = "waystones";

    private record SampleKey(BlockPos pos, Direction face) {}

    private static final Set<String> COMPAT_NAMESPACES = Set.of(
            CompatRegistry.NAMESPACE_AE2,
            CompatRegistry.NAMESPACE_MEKANISM,
            CompatRegistry.NAMESPACE_MEKANISM_GENERATORS,
            CompatRegistry.NAMESPACE_ORITECH,
            CompatRegistry.NAMESPACE_CREATE,
            CompatRegistry.NAMESPACE_THERMAL,
            CompatRegistry.NAMESPACE_GTCEU,
            CompatRegistry.NAMESPACE_GREGTECH,
            CompatRegistry.NAMESPACE_FUNCTIONAL_STORAGE,
            CompatRegistry.NAMESPACE_STORAGE_DRAWERS,
            CompatRegistry.NAMESPACE_SOPHISTICATED_STORAGE,
            CompatRegistry.NAMESPACE_SOPHISTICATED_CORE
    );

    private static boolean isCompatModBlock(Level level, BlockPos pos) {
        String namespace = CompatRegistry.namespaceOf(level, pos);
        return COMPAT_NAMESPACES.contains(namespace)
                || namespace.startsWith(CompatRegistry.NAMESPACE_THERMAL + "_");
    }

    private static void markInert(Level level, BlockPos pos, long now) {
        if (!isCompatModBlock(level, pos)) {
            INERT_BLOCK_CACHE.put(pos, now);
        }
    }

    private record Sample(long timestampMs, int[] itemSlots, int[] fluidTanks, int energyAmount, long totalItems, int totalFluid, long totalChemical, float[] sideMetrics) {}

    private static class SampleHistory {
        private Sample previousSample;
        private Sample lastSample;
        private long lastAccessMs;
        private long lastActiveTimeMs;
        private float lastItemTp;
        private float lastFluidTp;
        private float lastEnergyDelta;
        private float[] lastSideRates = new float[18];
        private int cachedItemSlotCount = -1;
        private long cachedMaxItemCapacity = 0L;

        public SampleHistory(Sample initialSample) {
            this.lastSample = initialSample;
            this.lastAccessMs = System.currentTimeMillis();
            this.lastActiveTimeMs = 0L;
        }

        public void addSample(Sample sample) {
            this.previousSample = this.lastSample;
            this.lastSample = sample;
            this.lastAccessMs = System.currentTimeMillis();
        }
    }

    public final TelemetryData sample(ServerLevel level, BlockPos pos) {
        return sample(level, pos, null);
    }

    public final TelemetryData sample(ServerLevel level, BlockPos pos, Direction hitFace) {
        if (level == null || pos == null || !level.isLoaded(pos)) {
            return TelemetryData.empty();
        }

        long now = System.currentTimeMillis();
        cleanupStaleEntries(now);

        Long inertTimestamp = INERT_BLOCK_CACHE.get(pos);
        if (inertTimestamp != null) {
            if (now - inertTimestamp < INERT_EXPIRE_MS && !isCompatModBlock(level, pos)) {
                return TelemetryData.empty();
            } else {
                INERT_BLOCK_CACHE.remove(pos);
            }
        }

        BlockState blockState = level.getBlockState(pos);
        boolean allowRedstone = ServerConfig.ALLOW_REDSTONE == null || ServerConfig.ALLOW_REDSTONE.get();
        boolean isRedstone = allowRedstone && VanillaRedstoneInspector.isRedstoneBlock(blockState);

        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) {
            if (isRedstone) {
                RedstoneData rsData = VanillaRedstoneInspector.sample(level, pos, blockState, null);
                return TelemetryData.ofRedstone(rsData);
            }
            markInert(level, pos, now);
            return TelemetryData.empty();
        }

        RedstoneData rsData = isRedstone ? VanillaRedstoneInspector.sample(level, pos, blockState, be) : null;

        boolean allowAe2 = ServerConfig.ALLOW_AE2 == null || ServerConfig.ALLOW_AE2.get();
        boolean isAe2Block = CompatRegistry.isAe2Block(level, pos);
        boolean isAe2ConnectionBlock = isAe2Block
                && (CompatRegistry.blockPathContains(level, pos, "cable")
                        || CompatRegistry.blockPathContains(level, pos, "multipart")
                        || CompatRegistry.blockPathContains(level, pos, "bus"));

        if ((isAe2ConnectionBlock && !allowAe2)
                || CompatRegistry.blockIsInNamespace(level, pos, WAYSTONE_NAMESPACE)) {
            markInert(level, pos, now);
            return TelemetryData.empty();
        }

        SampleKey sampleKey = new SampleKey(pos, hitFace);
        SampleHistory existingHistory = CACHE.get(sampleKey);

        boolean allowItems = ServerConfig.ALLOW_ITEMS == null || ServerConfig.ALLOW_ITEMS.get();
        boolean allowFluids = ServerConfig.ALLOW_FLUIDS == null || ServerConfig.ALLOW_FLUIDS.get();
        boolean allowEnergy = ServerConfig.ALLOW_ENERGY == null || ServerConfig.ALLOW_ENERGY.get();
        boolean allowKinetic = ServerConfig.ALLOW_KINETIC == null || ServerConfig.ALLOW_KINETIC.get();
        boolean allowChemicals = ServerConfig.ALLOW_CHEMICALS == null || ServerConfig.ALLOW_CHEMICALS.get();
        boolean allowSides = ServerConfig.ALLOW_SIDE_METRICS == null || ServerConfig.ALLOW_SIDE_METRICS.get();

        long currentItems = 0L;
        long maxItems = 0L;
        int currentFluid = 0;
        int maxFluid = 0;
        int currentEnergy = 0;
        int maxEnergy = 0;
        boolean hasCompatEnergy = false;
        boolean compatibilityActive = false;

        boolean hasAnyCapability = false;

        float[] sideMetrics = new float[18];

        IntArrayList allSlotCounts = new IntArrayList();

        var transporterOpt = MekanismTransporterInspector.inspect(be);
        boolean isTransporter = transporterOpt.isPresent() && transporterOpt.get().isTransporter();

        if (allowItems) {
            if (isTransporter) {
                var tData = transporterOpt.get();
                hasAnyCapability = true;
                currentItems = tData.currentItems();
                maxItems = tData.maxCapacity();
                for (int count : tData.slotCounts()) {
                    allSlotCounts.add(count);
                }
                if (allowSides) {
                    float[] sideCounts = tData.sideItemCounts();
                    for (int i = 0; i < 6; i++) {
                        sideMetrics[i] = sideCounts[i];
                    }
                }
            } else {
                if (allowSides) {
                    for (Direction side : Direction.values()) {
                        try {
                            ItemStorage itemHandler = lookupItemStorage(level, pos, side);
                            if (itemHandler != null && itemHandler.getSlots() > 0) {
                                int sideCount = 0;
                                for (int i = 0; i < itemHandler.getSlots(); i++) {
                                    var stack = itemHandler.getStackInSlot(i);
                                    if (!stack.isEmpty()) {
                                        sideCount += stack.getCount();
                                    }
                                }
                                sideMetrics[side.ordinal()] = (float) sideCount;
                            }
                        } catch (Throwable ignored) {
                        }
                    }
                }

                ItemStorage itemHandler = findItemStorage(level, pos, hitFace);

                if (itemHandler != null && itemHandler.getSlots() > 0) {
                    hasAnyCapability = true;
                    int slotCount = itemHandler.getSlots();
                    boolean useCachedLimit = existingHistory != null && existingHistory.cachedItemSlotCount == slotCount && existingHistory.cachedMaxItemCapacity > 0;
                    long handlerMaxCap = 0L;

                    if (useCachedLimit) {
                        handlerMaxCap = existingHistory.cachedMaxItemCapacity;
                        for (int i = 0; i < slotCount; i++) {
                            var stack = itemHandler.getStackInSlot(i);
                            if (!stack.isEmpty()) {
                                int count = stack.getCount();
                                currentItems += count;
                                allSlotCounts.add(count);
                            } else {
                                allSlotCounts.add(0);
                            }
                        }
                    } else {
                        for (int i = 0; i < slotCount; i++) {
                            handlerMaxCap += itemHandler.getSlotLimit(i);
                            var stack = itemHandler.getStackInSlot(i);
                            if (!stack.isEmpty()) {
                                int count = stack.getCount();
                                currentItems += count;
                                allSlotCounts.add(count);
                            } else {
                                allSlotCounts.add(0);
                            }
                        }
                        if (existingHistory != null) {
                            existingHistory.cachedItemSlotCount = slotCount;
                            existingHistory.cachedMaxItemCapacity = handlerMaxCap;
                        }
                    }
                    maxItems += handlerMaxCap;
                }
            }
        }

        int[] itemSlots = allSlotCounts.toIntArray();

        String fluidName = "";
        IntArrayList allTankAmounts = new IntArrayList();

        if (allowFluids) {
            if (allowSides) {
                for (Direction side : Direction.values()) {
                    try {
                        FluidStorage fluidHandler = lookupFluidStorage(level, pos, side);
                        if (fluidHandler != null && fluidHandler.getTanks() > 0) {
                            float sideFluidAmount = 0.0f;
                            for (int i = 0; i < fluidHandler.getTanks(); i++) {
                                if (!fluidHandler.isTankEmpty(i)) {
                                    sideFluidAmount += fluidHandler.getTankAmount(i);
                                }
                            }
                            sideMetrics[6 + side.ordinal()] = sideFluidAmount;
                        }
                    } catch (Throwable ignored) {
                    }
                }
            }

            FluidStorage fluidHandler = findFluidStorage(level, pos, hitFace);

            if (fluidHandler != null && fluidHandler.getTanks() > 0) {
                hasAnyCapability = true;
                for (int i = 0; i < fluidHandler.getTanks(); i++) {
                    long tankCap = fluidHandler.getTankCapacity(i);
                    if (!fluidHandler.isTankEmpty(i)) {
                        long amount = fluidHandler.getTankAmount(i);
                        currentFluid += (int) amount;
                        allTankAmounts.add((int) amount);
                        if (fluidName.isEmpty()) {
                            fluidName = fluidHandler.getTankName(i);
                        }
                    } else {
                        allTankAmounts.add(0);
                    }
                    maxFluid += (int) tankCap;
                }
            }
        }
        int[] fluidTanks = allTankAmounts.toIntArray();

        if (allowChemicals && allowSides) {
            for (Direction side : SIDES_TO_QUERY) {
                try {
                    var chemOpt = MekanismChemicalInspector.inspectChemicals(level, pos, side);
                    if (chemOpt.isPresent()) {
                        sideMetrics[12 + side.ordinal()] = (float) chemOpt.get().amount();
                    }
                } catch (Throwable ignored) {
                }
            }
        }

        String namespace = CompatRegistry.namespaceOf(level, pos);
        boolean isOritechBlock = CompatRegistry.NAMESPACE_ORITECH.equals(namespace);
        if (allowEnergy && (!isOritechBlock || (!level.isClientSide()
                && OritechInspector.shouldUseEnergyBufferFallback(be)))) {
            EnergyStorage energyStorage = findEnergyStorage(level, pos, hitFace);
            if (energyStorage != null) {
                int maxCap = energyStorage.getMaxEnergyStored();
                if (maxCap > 0) {
                    hasAnyCapability = true;
                    hasCompatEnergy = true;
                    currentEnergy += energyStorage.getEnergyStored();
                    maxEnergy += maxCap;
                }
            }
        }

        GeneratorData generatorData = allowEnergy && CompatRegistry.NAMESPACE_MEKANISM_GENERATORS.equals(namespace)
                ? MekanismGeneratorsInspector.inspect(be, CompatRegistry.pathOf(level, pos)) : null;
        if (generatorData != null) {
            hasAnyCapability = true;
            compatibilityActive = generatorData.active();
        }
        RecipeData recipeData = null;
        if (isOritechBlock) {
            GenericCompatInspector.Metrics oritechMetrics = OritechInspector.inspectTarget(be,
                    controllerPos -> level.isLoaded(controllerPos) ? level.getBlockEntity(controllerPos) : null,
                    false);
            compatibilityActive |= oritechMetrics.active();
            recipeData = oritechMetrics.recipeData();
            if (oritechMetrics.recognized() && (oritechMetrics.energyAvailable()
                    || oritechMetrics.active() || recipeData != null)) {
                hasAnyCapability = true;
            }
            if (allowEnergy && !hasCompatEnergy && oritechMetrics.energyAvailable()) {
                currentEnergy = saturatingEnergyAdd(currentEnergy, oritechMetrics.energyStored());
                maxEnergy = saturatingEnergyAdd(maxEnergy, oritechMetrics.energyCapacity());
                hasCompatEnergy = true;
            }
        }
        if (CompatRegistry.NAMESPACE_THERMAL.equals(namespace)
                || namespace.startsWith(CompatRegistry.NAMESPACE_THERMAL + "_")
                || CompatRegistry.isMekanismNamespace(namespace)
                || CompatRegistry.NAMESPACE_GTCEU.equals(namespace)
                || CompatRegistry.NAMESPACE_GREGTECH.equals(namespace)) {
            String adapterId = CompatRegistry.NAMESPACE_THERMAL.equals(namespace)
                    || namespace.startsWith(CompatRegistry.NAMESPACE_THERMAL + "_") ? "thermal.series"
                    : CompatRegistry.isMekanismNamespace(namespace) ? "mekanism.machine" : "gtceu";
            GenericCompatInspector.Metrics modMetrics = CompatRegistry.runAdapter(
                    adapterId, () -> GenericCompatInspector.inspect(be, namespace), GenericCompatInspector.Metrics.EMPTY);
            compatibilityActive |= modMetrics.active();
            recipeData = modMetrics.recipeData();
            if (recipeData != null) hasAnyCapability = true;
            if (modMetrics.recognized() && (modMetrics.energyAvailable() || compatibilityActive)) {
                hasAnyCapability = true;
            }
            if (allowEnergy && generatorData == null && !hasCompatEnergy && modMetrics.energyAvailable()) {
                currentEnergy = saturatingEnergyAdd(currentEnergy, modMetrics.energyStored());
                maxEnergy = saturatingEnergyAdd(maxEnergy, modMetrics.energyCapacity());
                hasCompatEnergy = true;
            }
        }

        if (allowEnergy && !hasCompatEnergy && CompatRegistry.NAMESPACE_MEKANISM.equals(namespace)) {
            MekanismHeatInspector.HeatMetrics heat = MekanismHeatInspector.inspect(level, pos, hitFace, be);
            if (heat.available()) {
                currentEnergy = saturatingEnergyAdd(currentEnergy, heat.heatEnergy());
                hasCompatEnergy = true;
                hasAnyCapability = true;
            }
        }

        float kineticSpeed = 0f;
        float kineticStress = 0f;
        float kineticCapacity = 0f;
        float kineticBlockStress = 0f;
        boolean isOverstressed = false;
        boolean hasKinetic = false;
        CreateKineticInspector.RotationDirection kineticDirection = CreateKineticInspector.RotationDirection.STATIONARY;

        if (allowKinetic) {
            try {
                var kineticOpt = CreateKineticInspector.inspectKinetic(level, pos, hitFace);
                if (kineticOpt.isPresent()) {
                    var kData = kineticOpt.get();
                    hasKinetic = true;
                    kineticSpeed = kData.speed();
                    kineticStress = kData.stress();
                    kineticCapacity = kData.capacity();
                    kineticBlockStress = kData.blockStress();
                    isOverstressed = kData.isOverstressed();
                    kineticDirection = kData.direction();
                    hasAnyCapability = true;
                }
            } catch (Throwable ignored) {
            }
        }

        boolean hasChemicals = false;
        String chemicalName = "";
        long chemicalAmount = 0L;
        long chemicalCapacity = 0L;

        if (allowChemicals) {
            try {
                var chemOpt = MekanismChemicalInspector.inspectChemicals(level, pos, hitFace);
                if (chemOpt.isPresent()) {
                    var chemData = chemOpt.get();
                    hasChemicals = true;
                    chemicalName = chemData.chemicalName();
                    chemicalAmount = chemData.amount();
                    chemicalCapacity = chemData.capacity();
                    hasAnyCapability = true;
                }
            } catch (Throwable ignored) {
            }
        }

        boolean isAe2Storage = allowAe2 && isAe2Block;
        boolean hasStorageCapacity = BlockCapacityReader.readCapacity(level, pos, hitFace).hasStorage()
                || CompatRegistry.isDrawerBlock(level, pos)
                || CompatRegistry.isSophisticatedStorageBlock(level, pos);

        boolean hasChemicalStorage = hasChemicals && chemicalCapacity > 0;

        if (!hasAnyCapability && !hasKinetic && !isAe2Storage && !hasStorageCapacity && !hasChemicalStorage) {
            markInert(level, pos, now);
            return TelemetryData.empty();
        }
        if ((maxItems == 0 && maxFluid == 0 && maxEnergy == 0 && !hasCompatEnergy && !compatibilityActive && recipeData == null && generatorData == null
                && !hasKinetic && !isAe2Storage && !hasStorageCapacity && !hasChemicalStorage)) {
            markInert(level, pos, now);
            return TelemetryData.empty();
        }

        INERT_BLOCK_CACHE.remove(pos);

        Sample currentSample = new Sample(now, itemSlots, fluidTanks, currentEnergy, currentItems, currentFluid, chemicalAmount, sideMetrics);
        SampleHistory history = CACHE.computeIfAbsent(sampleKey, p -> new SampleHistory(currentSample));

        if (now - history.lastSample.timestampMs() >= 100L) {
            history.addSample(currentSample);
        }

        float itemThroughput = 0f;
        float fluidThroughput = 0f;
        float energyDelta = 0f;
        float[] sideRates = new float[18];
        float itemNetRate = 0f;
        float fluidNetRate = 0f;
        float energyNetRate = 0f;
        float chemicalNetRate = 0f;

        if (history.previousSample != null) {
            float timeDiffSec = (history.lastSample.timestampMs() - history.previousSample.timestampMs()) / 1000f;
            if (timeDiffSec > 0) {
                int[] prevSlots = history.previousSample.itemSlots();
                int[] currSlots = history.lastSample.itemSlots();
                long slotDeltaSum = 0L;
                int maxLen = Math.max(prevSlots.length, currSlots.length);
                for (int i = 0; i < maxLen; i++) {
                    int p = i < prevSlots.length ? prevSlots[i] : 0;
                    int c = i < currSlots.length ? currSlots[i] : 0;
                    slotDeltaSum += Math.abs(c - p);
                }
                itemThroughput = (slotDeltaSum / 2.0f) / timeDiffSec;
                itemNetRate = (history.lastSample.totalItems() - history.previousSample.totalItems()) / timeDiffSec;

                if (isTransporter) {
                    float transporterRate = transporterOpt.get().throughputRate();
                    if (transporterRate > 0.001f) {
                        itemThroughput = Math.max(itemThroughput, transporterRate);
                    }
                }

                int[] prevTanks = history.previousSample.fluidTanks();
                int[] currTanks = history.lastSample.fluidTanks();
                long tankDeltaSum = 0L;
                int maxTankLen = Math.max(prevTanks.length, currTanks.length);
                for (int i = 0; i < maxTankLen; i++) {
                    int p = i < prevTanks.length ? prevTanks[i] : 0;
                    int c = i < currTanks.length ? currTanks[i] : 0;
                    tankDeltaSum += Math.abs(c - p);
                }
                fluidThroughput = (tankDeltaSum / 2.0f) / timeDiffSec;
                fluidNetRate = (history.lastSample.totalFluid() - history.previousSample.totalFluid()) / timeDiffSec;
                chemicalNetRate = (history.lastSample.totalChemical() - history.previousSample.totalChemical()) / timeDiffSec;

                float timeDiffTicks = timeDiffSec * 20f;
                energyDelta = (history.lastSample.energyAmount() - history.previousSample.energyAmount()) / timeDiffTicks;
                energyNetRate = energyDelta;

                float[] prevSideMetrics = history.previousSample.sideMetrics();
                float[] currSideMetrics = history.lastSample.sideMetrics();
                if (prevSideMetrics != null && currSideMetrics != null) {
                    for (int i = 0; i < 18; i++) {
                        float p = i < prevSideMetrics.length ? prevSideMetrics[i] : 0.0f;
                        float c = i < currSideMetrics.length ? currSideMetrics[i] : 0.0f;
                        float rate = Math.abs(c - p) / timeDiffSec;
                        if (rate > 0.001f && !isTransporter) {
                            Direction side = Direction.values()[i % 6];
                            boolean hasTarget = (i < 6)
                                    ? StorageAccess.hasAdjacentItemTarget(level, pos, side)
                                    : (i < 12
                                            ? StorageAccess.hasAdjacentFluidTarget(level, pos, side)
                                            : MekanismChemicalInspector.hasAdjacentChemicalTarget(level, pos, side));
                            if (!hasTarget) {
                                rate = 0.0f;
                            }
                        }
                        sideRates[i] = rate;
                    }
                }
            }
        }

        if (isTransporter && itemThroughput <= 0.001f) {
            itemThroughput = transporterOpt.get().throughputRate();
        }

        boolean hasImmediateActivity = itemThroughput > 0.001f || fluidThroughput > 0.001f || Math.abs(energyDelta) > 0.1f
                || Math.abs(kineticSpeed) > 0.001f || compatibilityActive;
        if (hasImmediateActivity) {
            history.lastActiveTimeMs = now;
            history.lastItemTp = Math.max(history.lastItemTp, itemThroughput);
            history.lastFluidTp = Math.max(history.lastFluidTp, fluidThroughput);
            if (Math.abs(energyDelta) > 0.1f) {
                history.lastEnergyDelta = energyDelta;
            }
            for (int i = 0; i < 18; i++) {
                if (sideRates[i] > 0.001f) {
                    history.lastSideRates[i] = Math.max(history.lastSideRates[i], sideRates[i]);
                }
            }
        }

        boolean isActive = (now - history.lastActiveTimeMs) < 1500L;
        if (isActive) {
            if (itemThroughput == 0f) itemThroughput = history.lastItemTp;
            if (fluidThroughput == 0f) fluidThroughput = history.lastFluidTp;
            if (energyDelta == 0f) energyDelta = history.lastEnergyDelta;
            for (int i = 0; i < 18; i++) {
                if (sideRates[i] == 0f && history.lastSideRates[i] > 0f) {
                    sideRates[i] = history.lastSideRates[i];
                }
            }
        } else {
            history.lastItemTp = 0f;
            history.lastFluidTp = 0f;
            history.lastEnergyDelta = 0f;
            Arrays.fill(history.lastSideRates, 0f);
            Arrays.fill(sideRates, 0f);
        }

        float chemicalThroughput = 0f;
        for (int i = 12; i < 18; i++) {
            chemicalThroughput += sideRates[i];
        }

        boolean hasAe2Network = false;
        float aePowerRate = 0f;
        float aePowerDrain = 0f;
        float aeSubnetDrain = 0f;
        int aeSubnetCount = 0;
        double aeStoredPower = 0.0;
        double aeMaxPower = 0.0;
        byte aeStabilityState = 0;
        boolean aeIsCreative = false;
        int aeUsedChannels = 0;
        int aeMaxChannels = 0;

        if (allowAe2) {
            try {
                var aeOpt = AE2NetworkInspector.inspectNetwork(level, pos, hitFace);
                if (aeOpt.isPresent()) {
                    var aeData = aeOpt.get();
                    hasAe2Network = true;
                    aePowerRate = aeData.powerRate();
                    aePowerDrain = aeData.powerDrain();
                    aeSubnetDrain = aeData.subnetDrain();
                    aeSubnetCount = aeData.subnetCount();
                    aeStoredPower = aeData.storedPower();
                    aeMaxPower = aeData.maxPower();
                    aeStabilityState = aeData.stabilityState();
                    aeIsCreative = aeData.isCreative();
                    aeUsedChannels = aeData.usedChannels();
                    aeMaxChannels = aeData.maxChannels();
                    hasAnyCapability = true;
                }
            } catch (Throwable ignored) {
            }
        }

        short disabledMask = 0;
        if (!allowItems) disabledMask |= TelemetryData.MASK_ITEMS;
        if (!allowFluids) disabledMask |= TelemetryData.MASK_FLUIDS;
        if (!allowEnergy) disabledMask |= TelemetryData.MASK_ENERGY;
        if (!allowKinetic) disabledMask |= TelemetryData.MASK_KINETIC;
        if (!allowChemicals) disabledMask |= TelemetryData.MASK_CHEMICALS;
        if (!allowSides) disabledMask |= TelemetryData.MASK_SIDES;
        if (!allowAe2) disabledMask |= TelemetryData.MASK_AE2;

        boolean isFluidStorage = maxFluid > 0
                && (CompatRegistry.isFluidTankBlock(level, pos) || maxFluid >= maxItems);

        boolean isChemicalStorage = hasChemicals && chemicalCapacity > 0
                && maxFluid == 0 && maxEnergy == 0;

        boolean suppressItems = (isFluidStorage || isChemicalStorage) && itemThroughput <= 0.001f;

        boolean hasItems = maxItems > 0 && !suppressItems;
        boolean hasFluids = maxFluid > 0;
        boolean hasEnergy = maxEnergy > 0 || hasCompatEnergy;

        TelemetryData.BottleneckState state;
        if (isOverstressed) {
            state = TelemetryData.BottleneckState.OVERLOADED;
        } else if (recipeData != null) {
            state = recipeData.bottleneckState();
        } else if (generatorData != null) {
            state = generatorData.active() ? TelemetryData.BottleneckState.OPTIMAL : TelemetryData.BottleneckState.IDLE;
        } else if (hasAe2Network && aeStabilityState == (byte) AE2NetworkInspector.AE2StabilityState.BROWNOUT.ordinal()) {
            state = TelemetryData.BottleneckState.STARVED;
        } else if (hasKinetic && Math.abs(kineticSpeed) > 0.001f) {
            state = TelemetryData.BottleneckState.OPTIMAL;
        } else if (hasKinetic && Math.abs(kineticSpeed) <= 0.001f) {
            state = TelemetryData.BottleneckState.STARVED;
        } else if (isActive) {
            state = TelemetryData.BottleneckState.OPTIMAL;
        } else if (hasAe2Network) {
            if (aeStabilityState == (byte) AE2NetworkInspector.AE2StabilityState.STABLE.ordinal()
                    || aeStabilityState == (byte) AE2NetworkInspector.AE2StabilityState.CREATIVE.ordinal()) {
                state = TelemetryData.BottleneckState.OPTIMAL;
            } else {
                state = TelemetryData.BottleneckState.IDLE;
            }
        } else {
            if (hasEnergy && maxEnergy > 0 && currentEnergy == 0) {
                state = TelemetryData.BottleneckState.STARVED;
            } else {
                float itemFillRatio = maxItems > 0 ? (float) currentItems / maxItems : 0.0f;
                float fluidFillRatio = maxFluid > 0 ? (float) currentFluid / maxFluid : 0.0f;

                boolean isOutputClogged = (hasItems || hasFluids) && (itemFillRatio > 0.90f || fluidFillRatio > 0.90f);

                if (isOutputClogged) {
                    state = TelemetryData.BottleneckState.CLOGGED;
                } else {
                    state = TelemetryData.BottleneckState.IDLE;
                }
            }
        }

        long storageCurrent = 0L;
        long storageMax = 0L;
        float primaryNetRate = 0f;
        boolean hasStorage = false;
        boolean isInfiniteStorage = false;

        if (CompatRegistry.isDrawerBlock(level, pos)) {
            try {
                var drawerOpt = DrawerStorageAdapter.inspectDrawer(level, pos, hitFace);
                if (drawerOpt.isPresent() && !drawerOpt.get().isEmpty()) {
                    var drawer = drawerOpt.get();
                    storageCurrent = drawer.storedItems();
                    storageMax = drawer.maxCapacity();
                    primaryNetRate = itemNetRate;
                    hasStorage = true;
                    if (drawer.isInfinite()) {
                        isInfiniteStorage = true;
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        if (!hasStorage && CompatRegistry.isSophisticatedStorageBlock(level, pos)) {
            try {
                var ssOpt = SophisticatedStorageAdapter.inspectStorage(level, pos, hitFace);
                if (ssOpt.isPresent() && !ssOpt.get().isEmpty()) {
                    var ss = ssOpt.get();
                    storageCurrent = ss.storedItems();
                    storageMax = ss.maxCapacity();
                    primaryNetRate = itemNetRate;
                    hasStorage = true;
                    if (ss.isInfinite()) {
                        isInfiniteStorage = true;
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        if (allowAe2) {
            try {
                var aeCellOpt = AE2NetworkInspector.inspectCellStorage(level, pos);
                if (aeCellOpt.isPresent() && aeCellOpt.get().isCellStorage()) {
                    var aeCell = aeCellOpt.get();
                    storageCurrent = aeCell.usedBytes();
                    storageMax = aeCell.totalBytes();
                    primaryNetRate = itemNetRate;
                    hasStorage = true;
                    if (aeCell.isInfinite()) {
                        isInfiniteStorage = true;
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        if (!hasStorage && isChemicalStorage) {
            storageCurrent = chemicalAmount;
            storageMax = chemicalCapacity;
            primaryNetRate = chemicalNetRate;
            hasStorage = true;
            if (chemicalCapacity >= TelemetryData.INFINITE_CAPACITY) {
                isInfiniteStorage = true;
            }
        }

        if (!hasStorage && isFluidStorage && maxFluid > 0) {
            storageCurrent = currentFluid;
            storageMax = maxFluid;
            primaryNetRate = fluidNetRate;
            hasStorage = true;
            if (maxFluid >= TelemetryData.INFINITE_CAPACITY) {
                isInfiniteStorage = true;
            }
        }

        if (!hasStorage) {
            StorageCapacity cap = BlockCapacityReader.readCapacity(level, pos, hitFace);
            if (cap.hasStorage()) {
                storageCurrent = cap.current();
                storageMax = cap.max();
                hasStorage = true;
                if (cap.isInfinite()) {
                    isInfiniteStorage = true;
                }
                primaryNetRate = switch (cap.type()) {
                    case FLUID -> fluidNetRate;
                    case ENERGY -> energyNetRate;
                    default -> isTransporter ? 0f : itemNetRate;
                };
            }
        }

        boolean isInfinite = isInfiniteStorage
                || (storageMax >= TelemetryData.INFINITE_CAPACITY)
                || (hasAe2Network && aeIsCreative);

        boolean isDraining = primaryNetRate < -0.001f;

        byte logisticsFlags = 0;
        if (hasStorage) {
            logisticsFlags |= TelemetryData.FLAG_LOGISTICS_HAS_STORAGE;
        }
        if (isInfinite) {
            logisticsFlags |= TelemetryData.FLAG_LOGISTICS_IS_INFINITE;
        }
        if (isDraining) {
            logisticsFlags |= TelemetryData.FLAG_LOGISTICS_IS_DRAINING;
        }

        DirectionalCapabilityScanner.TargetedResult targetedDiag = (hitFace != null)
                ? DirectionalCapabilityScanner.scan(
                        level, pos, hitFace, be,
                        sideRates[hitFace.ordinal()],
                        sideRates[6 + hitFace.ordinal()],
                        sideRates[12 + hitFace.ordinal()],
                        currentItems, maxItems,
                        currentFluid, maxFluid,
                        currentEnergy, maxEnergy)
                : DirectionalCapabilityScanner.TargetedResult.NONE;

        return new TelemetryData(
                itemThroughput, hasItems,
                fluidThroughput, hasFluids, fluidName, currentFluid, maxFluid,
                energyDelta, hasEnergy,
                chemicalThroughput, hasChemicals, chemicalName, chemicalAmount, chemicalCapacity,
                kineticSpeed, kineticStress, kineticCapacity, kineticBlockStress, hasKinetic, kineticDirection,
                state, allSlotCounts, allTankAmounts, sideRates,
                disabledMask,
                hasAe2Network, aePowerRate, aePowerDrain, aeSubnetDrain, aeSubnetCount, aeStoredPower, aeMaxPower, aeStabilityState, aeIsCreative, aeUsedChannels, aeMaxChannels,
                storageCurrent, storageMax, primaryNetRate, logisticsFlags,
                targetedDiag.face(), targetedDiag.io(), targetedDiag.state(), targetedDiag.throughput(),
                rsData, recipeData,
                new TelemetryData.ResourceSnapshot(allowItems ? currentItems : -1L, allowEnergy ? currentEnergy : -1L, hitFace)
        ).withGeneratorData(generatorData);
    }

    private static int saturatingEnergyAdd(int current, long additional) {
        long total = (long) current + additional;
        return (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, total));
    }

    final ItemStorage findItemStorage(Level level, BlockPos pos, Direction hitFace) {
        if (hitFace != null) {
            ItemStorage h = lookupItemStorage(level, pos, hitFace);
            if (h != null && h.getSlots() > 0) return h;
        }
        ItemStorage h = lookupItemStorage(level, pos, null);
        if (h != null && h.getSlots() > 0) return h;
        for (Direction side : Direction.values()) {
            h = lookupItemStorage(level, pos, side);
            if (h != null && h.getSlots() > 0) return h;
        }
        return null;
    }

    private FluidStorage findFluidStorage(Level level, BlockPos pos, Direction hitFace) {
        if (hitFace != null) {
            FluidStorage h = lookupFluidStorage(level, pos, hitFace);
            if (h != null && h.getTanks() > 0) return h;
        }
        FluidStorage h = lookupFluidStorage(level, pos, null);
        if (h != null && h.getTanks() > 0) return h;
        for (Direction side : Direction.values()) {
            h = lookupFluidStorage(level, pos, side);
            if (h != null && h.getTanks() > 0) return h;
        }
        return null;
    }

    private EnergyStorage findEnergyStorage(Level level, BlockPos pos, Direction hitFace) {
        return StorageAccess.energyBuffer(level, pos, hitFace);
    }

    private static void cleanupStaleEntries(long now) {
        if (now - lastCleanupMs < CLEANUP_INTERVAL_MS) {
            return;
        }
        lastCleanupMs = now;
        CACHE.entrySet().removeIf(entry -> now - entry.getValue().lastAccessMs > CLEANUP_EXPIRE_MS);
        INERT_BLOCK_CACHE.entrySet().removeIf(entry -> now - entry.getValue() > INERT_EXPIRE_MS);
    }
}
