package com.alikuxac.machinemetrics.telemetry;

import com.alikuxac.machinemetrics.compat.create.CreateKineticInspector.RotationDirection;
import com.alikuxac.machinemetrics.config.ServerConfig;
import net.minecraft.core.Direction;
import it.unimi.dsi.fastutil.ints.IntArrayList;

public record TelemetryData(
        float itemThroughput,
        boolean hasItems,
        float fluidThroughput,
        boolean hasFluids,
        String fluidName,
        long fluidAmount,
        long fluidCapacity,
        float energyDelta,
        boolean hasEnergy,
        float chemicalThroughput,
        boolean hasChemicals,
        String chemicalName,
        long chemicalAmount,
        long chemicalCapacity,
        float kineticSpeed,
        float kineticStress,
        float kineticCapacity,
        float kineticBlockStress,
        boolean hasKinetic,
        RotationDirection kineticDirection,
        BottleneckState bottleneckState,
        IntArrayList allSlotCounts,
        IntArrayList allTankAmounts,
        float[] sideMetrics,
        short serverDisabledMask,
        boolean hasAe2Network,
        float aePowerRate,
        float aePowerDrain,
        float aeSubnetDrain,
        int aeSubnetCount,
        double aeStoredPower,
        double aeMaxPower,
        byte aeStabilityState,
        boolean aeIsCreative,
        int aeUsedChannels,
        int aeMaxChannels,
        long storageCurrent,
        long storageMax,
        float netRate,
        byte logisticsFlags,
        Direction targetedFace,
        DirectionalIo targetedIo,
        BottleneckState targetedState,
        float targetedThroughput,
        RedstoneData redstoneData,
        RecipeData recipeData,
        ResourceSnapshot resourceSnapshot,
        GeneratorData generatorData
) {
    public record ResourceSnapshot(long items, long energy, Direction face) {}

    public Direction sampledFace() {
        return resourceSnapshot != null ? resourceSnapshot.face() : targetedFace;
    }

    public TelemetryData(
            float itemThroughput, boolean hasItems, float fluidThroughput, boolean hasFluids,
            String fluidName, long fluidAmount, long fluidCapacity, float energyDelta, boolean hasEnergy,
            float chemicalThroughput, boolean hasChemicals, String chemicalName, long chemicalAmount, long chemicalCapacity,
            float kineticSpeed, float kineticStress, float kineticCapacity, float kineticBlockStress, boolean hasKinetic,
            RotationDirection kineticDirection, BottleneckState bottleneckState, IntArrayList allSlotCounts,
            IntArrayList allTankAmounts, float[] sideMetrics, short serverDisabledMask, boolean hasAe2Network,
            float aePowerRate, float aePowerDrain, float aeSubnetDrain, int aeSubnetCount, double aeStoredPower,
            double aeMaxPower, byte aeStabilityState, boolean aeIsCreative, int aeUsedChannels, int aeMaxChannels,
            long storageCurrent, long storageMax, float netRate, byte logisticsFlags, Direction targetedFace,
            DirectionalIo targetedIo, BottleneckState targetedState, float targetedThroughput,
            RedstoneData redstoneData, RecipeData recipeData, ResourceSnapshot resourceSnapshot
    ) {
        this(itemThroughput, hasItems, fluidThroughput, hasFluids, fluidName, fluidAmount, fluidCapacity,
                energyDelta, hasEnergy, chemicalThroughput, hasChemicals, chemicalName, chemicalAmount, chemicalCapacity,
                kineticSpeed, kineticStress, kineticCapacity, kineticBlockStress, hasKinetic, kineticDirection,
                bottleneckState, allSlotCounts, allTankAmounts, sideMetrics, serverDisabledMask, hasAe2Network,
                aePowerRate, aePowerDrain, aeSubnetDrain, aeSubnetCount, aeStoredPower, aeMaxPower,
                aeStabilityState, aeIsCreative, aeUsedChannels, aeMaxChannels, storageCurrent, storageMax,
                netRate, logisticsFlags, targetedFace, targetedIo, targetedState, targetedThroughput,
                redstoneData, recipeData, resourceSnapshot, null);
    }

    public TelemetryData withGeneratorData(GeneratorData generator) {
        return new TelemetryData(itemThroughput, hasItems, fluidThroughput, hasFluids, fluidName, fluidAmount, fluidCapacity,
                energyDelta, hasEnergy, chemicalThroughput, hasChemicals, chemicalName, chemicalAmount, chemicalCapacity,
                kineticSpeed, kineticStress, kineticCapacity, kineticBlockStress, hasKinetic, kineticDirection,
                bottleneckState, allSlotCounts, allTankAmounts, sideMetrics, serverDisabledMask, hasAe2Network,
                aePowerRate, aePowerDrain, aeSubnetDrain, aeSubnetCount, aeStoredPower, aeMaxPower,
                aeStabilityState, aeIsCreative, aeUsedChannels, aeMaxChannels, storageCurrent, storageMax,
                netRate, logisticsFlags, targetedFace, targetedIo, targetedState, targetedThroughput,
                redstoneData, recipeData, resourceSnapshot, generator);
    }

    public TelemetryData(
            float itemThroughput,
            boolean hasItems,
            float fluidThroughput,
            boolean hasFluids,
            String fluidName,
            long fluidAmount,
            long fluidCapacity,
            float energyDelta,
            boolean hasEnergy,
            float chemicalThroughput,
            boolean hasChemicals,
            String chemicalName,
            long chemicalAmount,
            long chemicalCapacity,
            float kineticSpeed,
            float kineticStress,
            float kineticCapacity,
            float kineticBlockStress,
            boolean hasKinetic,
            RotationDirection kineticDirection,
            BottleneckState bottleneckState,
            IntArrayList allSlotCounts,
            IntArrayList allTankAmounts,
            float[] sideMetrics,
            short serverDisabledMask,
            boolean hasAe2Network,
            float aePowerRate,
            float aePowerDrain,
            float aeSubnetDrain,
            int aeSubnetCount,
            double aeStoredPower,
            double aeMaxPower,
            byte aeStabilityState,
            boolean aeIsCreative,
            int aeUsedChannels,
            int aeMaxChannels,
            long storageCurrent,
            long storageMax,
            float netRate,
            byte logisticsFlags,
            Direction targetedFace,
            DirectionalIo targetedIo,
            BottleneckState targetedState,
            float targetedThroughput,
            RedstoneData redstoneData,
            RecipeData recipeData
    ) {
        this(
                itemThroughput, hasItems, fluidThroughput, hasFluids, fluidName,
                fluidAmount, fluidCapacity, energyDelta, hasEnergy, chemicalThroughput,
                hasChemicals, chemicalName, chemicalAmount, chemicalCapacity, kineticSpeed,
                kineticStress, kineticCapacity, kineticBlockStress, hasKinetic, kineticDirection,
                bottleneckState, allSlotCounts, allTankAmounts, sideMetrics, serverDisabledMask,
                hasAe2Network, aePowerRate, aePowerDrain, aeSubnetDrain, aeSubnetCount,
                aeStoredPower, aeMaxPower, aeStabilityState, aeIsCreative, aeUsedChannels,
                aeMaxChannels, storageCurrent, storageMax, netRate, logisticsFlags,
                targetedFace, targetedIo, targetedState, targetedThroughput, redstoneData,
                recipeData, null
        );
    }

    public enum BottleneckState {
        OPTIMAL,
        STARVED,
        CLOGGED,
        OVERLOADED,
        IDLE
    }

    public static final short MASK_ITEMS = 1 << 0;
    public static final short MASK_FLUIDS = 1 << 1;
    public static final short MASK_ENERGY = 1 << 2;
    public static final short MASK_KINETIC = 1 << 3;
    public static final short MASK_CHEMICALS = 1 << 4;
    public static final short MASK_SIDES = 1 << 5;
    public static final short MASK_AE2 = 1 << 6;
    public static final short MASK_REDSTONE = 1 << 7;

    public static final byte FLAG_LOGISTICS_HAS_STORAGE = 1 << 0;
    public static final byte FLAG_LOGISTICS_IS_INFINITE  = 1 << 1;
    public static final byte FLAG_LOGISTICS_IS_DRAINING  = 1 << 2;

    public static final byte HAS_STORAGE = FLAG_LOGISTICS_HAS_STORAGE;
    public static final byte IS_INFINITE = FLAG_LOGISTICS_IS_INFINITE;
    public static final byte IS_DRAINING = FLAG_LOGISTICS_IS_DRAINING;

    public static final long INFINITE_CAPACITY = Long.MAX_VALUE / 2;

    public boolean hasStorage() {
        return (logisticsFlags & FLAG_LOGISTICS_HAS_STORAGE) != 0;
    }

    public boolean isStorageInfinite() {
        return (logisticsFlags & FLAG_LOGISTICS_IS_INFINITE) != 0;
    }

    public boolean isStorageDraining() {
        return (logisticsFlags & FLAG_LOGISTICS_IS_DRAINING) != 0;
    }

    public TelemetryData(
            float itemThroughput,
            boolean hasItems,
            float fluidThroughput,
            boolean hasFluids,
            float energyDelta,
            boolean hasEnergy,
            float chemicalThroughput,
            boolean hasChemicals,
            String chemicalName,
            long chemicalAmount,
            long chemicalCapacity,
            float kineticSpeed,
            float kineticStress,
            float kineticCapacity,
            float kineticBlockStress,
            boolean hasKinetic,
            RotationDirection kineticDirection,
            BottleneckState bottleneckState,
            IntArrayList allSlotCounts,
            IntArrayList allTankAmounts,
            float[] sideMetrics
    ) {
        this(
                itemThroughput, hasItems,
                fluidThroughput, hasFluids, "", 0L, 0L,
                energyDelta, hasEnergy,
                chemicalThroughput, hasChemicals, chemicalName, chemicalAmount, chemicalCapacity,
                kineticSpeed, kineticStress, kineticCapacity, kineticBlockStress, hasKinetic,
                kineticDirection, bottleneckState,
                allSlotCounts, allTankAmounts, sideMetrics,
                (short) 0,
                false, 0f, 0f, 0f, 0, 0.0, 0.0, (byte) 0, false, 0, 0,
                0L, 0L, 0.0f, (byte) 0
        );
    }

    public TelemetryData(
            float itemThroughput,
            boolean hasItems,
            float fluidThroughput,
            boolean hasFluids,
            float energyDelta,
            boolean hasEnergy,
            float chemicalThroughput,
            boolean hasChemicals,
            String chemicalName,
            long chemicalAmount,
            long chemicalCapacity,
            float kineticSpeed,
            float kineticStress,
            float kineticCapacity,
            float kineticBlockStress,
            boolean hasKinetic,
            RotationDirection kineticDirection,
            BottleneckState bottleneckState,
            IntArrayList allSlotCounts,
            IntArrayList allTankAmounts,
            float[] sideMetrics,
            short serverDisabledMask,
            boolean hasAe2Network,
            float aePowerRate,
            float aePowerDrain,
            float aeSubnetDrain,
            int aeSubnetCount,
            double aeStoredPower,
            double aeMaxPower,
            byte aeStabilityState,
            boolean aeIsCreative,
            int aeUsedChannels,
            int aeMaxChannels
    ) {
        this(
                itemThroughput, hasItems,
                fluidThroughput, hasFluids, "", 0L, 0L,
                energyDelta, hasEnergy,
                chemicalThroughput, hasChemicals, chemicalName, chemicalAmount, chemicalCapacity,
                kineticSpeed, kineticStress, kineticCapacity, kineticBlockStress, hasKinetic,
                kineticDirection, bottleneckState,
                allSlotCounts, allTankAmounts, sideMetrics,
                serverDisabledMask,
                hasAe2Network, aePowerRate, aePowerDrain, aeSubnetDrain, aeSubnetCount, aeStoredPower, aeMaxPower, aeStabilityState, aeIsCreative, aeUsedChannels, aeMaxChannels,
                0L, 0L, 0.0f, (byte) 0
        );
    }

    public TelemetryData(
            float itemThroughput,
            boolean hasItems,
            float fluidThroughput,
            boolean hasFluids,
            String fluidName,
            long fluidAmount,
            long fluidCapacity,
            float energyDelta,
            boolean hasEnergy,
            float chemicalThroughput,
            boolean hasChemicals,
            String chemicalName,
            long chemicalAmount,
            long chemicalCapacity,
            float kineticSpeed,
            float kineticStress,
            float kineticCapacity,
            float kineticBlockStress,
            boolean hasKinetic,
            RotationDirection kineticDirection,
            BottleneckState bottleneckState,
            IntArrayList allSlotCounts,
            IntArrayList allTankAmounts,
            float[] sideMetrics,
            short serverDisabledMask,
            boolean hasAe2Network,
            float aePowerRate,
            float aePowerDrain,
            float aeSubnetDrain,
            int aeSubnetCount,
            double aeStoredPower,
            double aeMaxPower,
            byte aeStabilityState,
            boolean aeIsCreative,
            int aeUsedChannels,
            int aeMaxChannels,
            long storageCurrent,
            long storageMax,
            float netRate,
            byte logisticsFlags
    ) {
        this(
                itemThroughput, hasItems,
                fluidThroughput, hasFluids, fluidName, fluidAmount, fluidCapacity,
                energyDelta, hasEnergy,
                chemicalThroughput, hasChemicals, chemicalName, chemicalAmount, chemicalCapacity,
                kineticSpeed, kineticStress, kineticCapacity, kineticBlockStress, hasKinetic,
                kineticDirection, bottleneckState,
                allSlotCounts, allTankAmounts, sideMetrics,
                serverDisabledMask,
                hasAe2Network, aePowerRate, aePowerDrain, aeSubnetDrain, aeSubnetCount, aeStoredPower, aeMaxPower, aeStabilityState, aeIsCreative, aeUsedChannels, aeMaxChannels,
                storageCurrent, storageMax, netRate, logisticsFlags,
                null, DirectionalIo.NONE, BottleneckState.IDLE, 0.0f,
                null, null
        );
    }

    public TelemetryData(
            float itemThroughput,
            boolean hasItems,
            float fluidThroughput,
            boolean hasFluids,
            String fluidName,
            long fluidAmount,
            long fluidCapacity,
            float energyDelta,
            boolean hasEnergy,
            float chemicalThroughput,
            boolean hasChemicals,
            String chemicalName,
            long chemicalAmount,
            long chemicalCapacity,
            float kineticSpeed,
            float kineticStress,
            float kineticCapacity,
            float kineticBlockStress,
            boolean hasKinetic,
            RotationDirection kineticDirection,
            BottleneckState bottleneckState,
            IntArrayList allSlotCounts,
            IntArrayList allTankAmounts,
            float[] sideMetrics,
            short serverDisabledMask,
            boolean hasAe2Network,
            float aePowerRate,
            float aePowerDrain,
            float aeSubnetDrain,
            int aeSubnetCount,
            double aeStoredPower,
            double aeMaxPower,
            byte aeStabilityState,
            boolean aeIsCreative,
            int aeUsedChannels,
            int aeMaxChannels,
            long storageCurrent,
            long storageMax,
            float netRate,
            byte logisticsFlags,
            Direction targetedFace,
            DirectionalIo targetedIo,
            BottleneckState targetedState,
            float targetedThroughput
    ) {
        this(
                itemThroughput, hasItems,
                fluidThroughput, hasFluids, fluidName, fluidAmount, fluidCapacity,
                energyDelta, hasEnergy,
                chemicalThroughput, hasChemicals, chemicalName, chemicalAmount, chemicalCapacity,
                kineticSpeed, kineticStress, kineticCapacity, kineticBlockStress, hasKinetic,
                kineticDirection, bottleneckState,
                allSlotCounts, allTankAmounts, sideMetrics,
                serverDisabledMask,
                hasAe2Network, aePowerRate, aePowerDrain, aeSubnetDrain, aeSubnetCount, aeStoredPower, aeMaxPower, aeStabilityState, aeIsCreative, aeUsedChannels, aeMaxChannels,
                storageCurrent, storageMax, netRate, logisticsFlags,
                targetedFace, targetedIo, targetedState, targetedThroughput,
                null, null
        );
    }

    public static final TelemetryData EMPTY = new TelemetryData(
            0.0f, false,
            0.0f, false, "", 0L, 0L,
            0.0f, false,
            0.0f, false, "", 0L, 0L,
            0.0f, 0.0f, 0.0f, 0.0f, false,
            RotationDirection.STATIONARY,
            BottleneckState.IDLE,
            new IntArrayList(), new IntArrayList(),
            new float[18],
            (short) 0,
            false, 0f, 0f, 0f, 0, 0.0, 0.0, (byte) 0, false, 0, 0,
            0L, 0L, 0.0f, (byte) 0,
            null, DirectionalIo.NONE, BottleneckState.IDLE, 0.0f,
            null, null
    );

    public static TelemetryData ofRedstone(RedstoneData redstoneData) {
        return new TelemetryData(
                0.0f, false,
                0.0f, false, "", 0L, 0L,
                0.0f, false,
                0.0f, false, "", 0L, 0L,
                0.0f, 0.0f, 0.0f, 0.0f, false,
                RotationDirection.STATIONARY,
                BottleneckState.IDLE,
                new IntArrayList(), new IntArrayList(),
                new float[18],
                (short) 0,
                false, 0f, 0f, 0f, 0, 0.0, 0.0, (byte) 0, false, 0, 0,
                0L, 0L, 0.0f, (byte) 0,
                null, DirectionalIo.NONE, BottleneckState.IDLE, 0.0f,
                redstoneData, null
        );
    }

    public static TelemetryData empty() {
        return EMPTY;
    }

    public boolean isEmpty() {
        return !hasItems && !hasFluids && !hasEnergy && !hasChemicals && !hasKinetic && !hasAe2Network && !hasStorage() && !hasRedstone() && recipeData == null && generatorData == null && serverDisabledMask == 0;
    }

    public boolean hasRedstone() {
        return redstoneData != null;
    }

    public boolean isRedstoneDisabledByServer() {
        return (serverDisabledMask & MASK_REDSTONE) != 0;
    }

    public boolean isItemsDisabledByServer() {
        return (serverDisabledMask & MASK_ITEMS) != 0;
    }

    public boolean isFluidsDisabledByServer() {
        return (serverDisabledMask & MASK_FLUIDS) != 0;
    }

    public boolean isEnergyDisabledByServer() {
        return (serverDisabledMask & MASK_ENERGY) != 0;
    }

    public boolean isKineticDisabledByServer() {
        return (serverDisabledMask & MASK_KINETIC) != 0;
    }

    public boolean isChemicalsDisabledByServer() {
        return (serverDisabledMask & MASK_CHEMICALS) != 0;
    }

    public boolean isSidesDisabledByServer() {
        return (serverDisabledMask & MASK_SIDES) != 0;
    }

    public boolean isAe2DisabledByServer() {
        return (serverDisabledMask & MASK_AE2) != 0;
    }

    public float getItemSideRate(Direction dir) {
        if (sideMetrics == null || dir == null) return 0.0f;
        return sideMetrics[dir.ordinal()];
    }

    public float getFluidSideRate(Direction dir) {
        if (sideMetrics == null || dir == null) return 0.0f;
        return sideMetrics[6 + dir.ordinal()];
    }

    public float getChemicalSideRate(Direction dir) {
        if (sideMetrics == null || dir == null || sideMetrics.length < 18) return 0.0f;
        return sideMetrics[12 + dir.ordinal()];
    }

    public boolean hasActiveSides() {
        if (sideMetrics == null) return false;
        for (float val : sideMetrics) {
            if (val > 0.01f) return true;
        }
        return false;
    }

    private static final int FNV_OFFSET_BASIS = 0x811C9DC5;
    private static final int FNV_PRIME = 0x01000193;

    private static int hashInt(int hash, int value) {
        for (int shift = 0; shift < 32; shift += 8) {
            hash = (hash ^ ((value >>> shift) & 0xFF)) * FNV_PRIME;
        }
        return hash;
    }

    private static int hashLong(int hash, long value) {
        for (int shift = 0; shift < 64; shift += 8) {
            hash = (hash ^ (int) ((value >>> shift) & 0xFFL)) * FNV_PRIME;
        }
        return hash;
    }

    private static int hashFloat(int hash, float value) {
        return hashInt(hash, Float.floatToIntBits(value));
    }

    private static int hashDouble(int hash, double value) {
        return hashLong(hash, Double.doubleToLongBits(value));
    }

    private static int hashBoolean(int hash, boolean value) {
        return hashInt(hash, value ? 1 : 0);
    }

    private static int hashString(int hash, String value) {
        return hashInt(hash, value != null ? value.hashCode() : 0);
    }

    /**
     * Compact fingerprint of the fields carried by {@code SyncTelemetryPayload}.
     * The server uses it as a cheap first check for an unchanged machine before
     * falling back to the detailed deadband comparison and full payload encoding.
     */
    public byte stateHash() {
        int hash = FNV_OFFSET_BASIS;
        hash = hashFloat(hash, itemThroughput);
        hash = hashBoolean(hash, hasItems);
        hash = hashFloat(hash, fluidThroughput);
        hash = hashBoolean(hash, hasFluids);
        hash = hashString(hash, fluidName);
        hash = hashLong(hash, fluidAmount);
        hash = hashLong(hash, fluidCapacity);
        hash = hashFloat(hash, energyDelta);
        hash = hashBoolean(hash, hasEnergy);
        hash = hashFloat(hash, chemicalThroughput);
        hash = hashBoolean(hash, hasChemicals);
        hash = hashString(hash, chemicalName);
        hash = hashLong(hash, chemicalAmount);
        hash = hashLong(hash, chemicalCapacity);
        hash = hashFloat(hash, kineticSpeed);
        hash = hashFloat(hash, kineticStress);
        hash = hashFloat(hash, kineticCapacity);
        hash = hashFloat(hash, kineticBlockStress);
        hash = hashBoolean(hash, hasKinetic);
        hash = hashInt(hash, kineticDirection != null ? kineticDirection.ordinal() : -1);
        hash = hashInt(hash, bottleneckState != null ? bottleneckState.ordinal() : -1);
        if (sideMetrics != null) {
            for (float sideMetric : sideMetrics) {
                hash = hashFloat(hash, sideMetric);
            }
        }
        hash = hashInt(hash, serverDisabledMask);
        hash = hashBoolean(hash, hasAe2Network);
        hash = hashFloat(hash, aePowerRate);
        hash = hashFloat(hash, aePowerDrain);
        hash = hashFloat(hash, aeSubnetDrain);
        hash = hashInt(hash, aeSubnetCount);
        hash = hashDouble(hash, aeStoredPower);
        hash = hashDouble(hash, aeMaxPower);
        hash = hashInt(hash, aeStabilityState);
        hash = hashBoolean(hash, aeIsCreative);
        hash = hashInt(hash, aeUsedChannels);
        hash = hashInt(hash, aeMaxChannels);
        hash = hashLong(hash, storageCurrent);
        hash = hashLong(hash, storageMax);
        hash = hashFloat(hash, netRate);
        hash = hashInt(hash, logisticsFlags);
        hash = hashInt(hash, targetedFace != null ? targetedFace.get3DDataValue() : -1);
        hash = hashInt(hash, targetedIo != null ? targetedIo.getId() : 0);
        hash = hashInt(hash, targetedState != null ? targetedState.ordinal() : -1);
        hash = hashFloat(hash, targetedThroughput);
        hash = hashInt(hash, redstoneData != null ? redstoneData.hashCode() : 0);
        hash = hashInt(hash, recipeData != null ? recipeData.hashCode() : 0);
        hash = hashInt(hash, generatorData != null ? generatorData.hashCode() : 0);
        return (byte) ((hash >>> 24) ^ (hash >>> 16) ^ (hash >>> 8) ^ hash);
    }

    public boolean hasSignificantDelta(TelemetryData other) {
        if (other == null) return true;
        if (!java.util.Objects.equals(resourceSnapshot, other.resourceSnapshot)) return true;
        if (!java.util.Objects.equals(recipeData, other.recipeData)) return true;
        if (!java.util.Objects.equals(generatorData, other.generatorData)) return true;
        if (this.serverDisabledMask != other.serverDisabledMask) return true;
        if (this.bottleneckState != other.bottleneckState) return true;
        if (this.kineticDirection != other.kineticDirection) return true;
        if (this.hasItems != other.hasItems || this.hasFluids != other.hasFluids || this.hasEnergy != other.hasEnergy || this.hasChemicals != other.hasChemicals || this.hasKinetic != other.hasKinetic || this.hasAe2Network != other.hasAe2Network) return true;
        if (this.hasAe2Network) {
            if (this.aeStabilityState != other.aeStabilityState) return true;
            if (this.aeIsCreative != other.aeIsCreative) return true;
            if (this.aeUsedChannels != other.aeUsedChannels) return true;
            if (this.aeSubnetCount != other.aeSubnetCount) return true;
            if (Math.abs(this.aePowerRate - other.aePowerRate) > 1.0f) return true;
            float maxDrain = Math.max(Math.abs(this.aePowerDrain), Math.abs(other.aePowerDrain));
            float drainDeadband = Math.max(1.0f, maxDrain * 0.05f);
            if (Math.abs(this.aePowerDrain - other.aePowerDrain) > drainDeadband) return true;
            float maxSubnetDrain = Math.max(Math.abs(this.aeSubnetDrain), Math.abs(other.aeSubnetDrain));
            float subnetDrainDeadband = Math.max(1.0f, maxSubnetDrain * 0.05f);
            if (Math.abs(this.aeSubnetDrain - other.aeSubnetDrain) > subnetDrainDeadband) return true;
            if (Math.abs(this.aeStoredPower - other.aeStoredPower) > 10.0) return true;
            if (Math.abs(this.aeMaxPower - other.aeMaxPower) > 10.0) return true;
        }
        if (Math.abs(this.itemThroughput - other.itemThroughput) > 0.1f) return true;
        if (Math.abs(this.fluidThroughput - other.fluidThroughput) > 1.0f) return true;
        if (this.fluidAmount != other.fluidAmount) return true;
        if (this.fluidCapacity != other.fluidCapacity) return true;
        if (this.fluidName != null ? !this.fluidName.equals(other.fluidName) : other.fluidName != null) return true;
        if (Math.abs(this.chemicalThroughput - other.chemicalThroughput) > 1.0f) return true;
        if (Math.abs(this.energyDelta - other.energyDelta) > 1.0f) return true;
        if (Math.abs(this.kineticSpeed - other.kineticSpeed) > 0.1f) return true;
        if (Math.abs(this.kineticStress - other.kineticStress) > 0.5f) return true;
        if (Math.abs(this.kineticCapacity - other.kineticCapacity) > 0.5f) return true;
        if (Math.abs(this.kineticBlockStress - other.kineticBlockStress) > 0.5f) return true;
        if (this.chemicalAmount != other.chemicalAmount) return true;
        if (this.chemicalCapacity != other.chemicalCapacity) return true;

        if (this.targetedFace != other.targetedFace) return true;
        if (this.targetedIo != other.targetedIo) return true;
        if (this.targetedState != other.targetedState) return true;
        if (Math.abs(this.targetedThroughput - other.targetedThroughput) > 0.05f) return true;
        if (this.logisticsFlags != other.logisticsFlags) return true;
        if (Math.abs(this.netRate - other.netRate) > 0.05f) return true;
        if (this.storageMax != other.storageMax) return true;
        if (this.storageMax > 0 && !isStorageInfinite() && this.storageMax < (Long.MAX_VALUE / 2)) {
            double deadbandPct = ServerConfig.STORAGE_SYNC_DEADBAND_PERCENT != null ? ServerConfig.STORAGE_SYNC_DEADBAND_PERCENT.get() : 1.0;
            double deltaPct = (Math.abs(this.storageCurrent - other.storageCurrent) / (double) this.storageMax) * 100.0;
            if (deltaPct > deadbandPct) return true;
            if ((this.storageCurrent == 0) != (other.storageCurrent == 0)) return true;
            if ((this.storageCurrent == this.storageMax) != (other.storageCurrent == other.storageMax)) return true;
        } else if (this.storageCurrent != other.storageCurrent) {
            return true;
        }

        if ((this.redstoneData == null) != (other.redstoneData == null)) return true;
        if (this.redstoneData != null && !this.redstoneData.equals(other.redstoneData)) return true;

        if (this.sideMetrics != null && other.sideMetrics != null) {
            int len = Math.min(this.sideMetrics.length, other.sideMetrics.length);
            for (int i = 0; i < len; i++) {
                if (Math.abs(this.sideMetrics[i] - other.sideMetrics[i]) > 0.5f) {
                    return true;
                }
            }
        }
        return false;
    }
}
