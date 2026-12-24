package com.alikuxac.machinemetrics.platform.storage;

import com.alikuxac.machinemetrics.compat.CompatRegistry;
import com.alikuxac.machinemetrics.compat.mekanism.MekanismBoundingBlockInspector;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.function.Function;

public final class StorageAccess {

    public interface Lookup {
        @Nullable
        ItemStorage item(Level level, BlockPos pos, @Nullable Direction side);

        @Nullable
        FluidStorage fluid(Level level, BlockPos pos, @Nullable Direction side);

        @Nullable
        EnergyStorage energy(Level level, BlockPos pos, @Nullable Direction side);
    }

    private static Lookup lookup = new Lookup() {
        @Override
        public ItemStorage item(Level level, BlockPos pos, Direction side) {
            return null;
        }

        @Override
        public FluidStorage fluid(Level level, BlockPos pos, Direction side) {
            return null;
        }

        @Override
        public EnergyStorage energy(Level level, BlockPos pos, Direction side) {
            return null;
        }
    };

    private StorageAccess() {}

    public static void setLookup(Lookup impl) {
        lookup = impl;
    }

    public static ItemStorage item(Level level, BlockPos pos, @Nullable Direction side) {
        try {
            return lookup.item(level, pos, side);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static FluidStorage fluid(Level level, BlockPos pos, @Nullable Direction side) {
        try {
            return lookup.fluid(level, pos, side);
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static EnergyStorage energy(Level level, BlockPos pos, @Nullable Direction side) {
        if (level != null && pos != null && level.isClientSide()
                && CompatRegistry.NAMESPACE_ORITECH.equals(CompatRegistry.namespaceOf(level, pos))) {
            return null;
        }
        try {
            EnergyStorage storage = lookup.energy(level, pos, side);
            if (storage == null) return null;
            int capacity = storage.getMaxEnergyStored();
            int stored = storage.getEnergyStored();
            return new EnergyStorage() {
                @Override
                public int getEnergyStored() {
                    return stored;
                }

                @Override
                public int getMaxEnergyStored() {
                    return capacity;
                }

                @Override
                public boolean canReceive() {
                    try {
                        return storage.canReceive();
                    } catch (RuntimeException | LinkageError ignored) {
                        return false;
                    }
                }
                @Override
                public boolean canExtract() {
                    try {
                        return storage.canExtract();
                    } catch (RuntimeException | LinkageError ignored) {
                        return false;
                    }
                }
            };
        } catch (Throwable ignored) {
            return null;
        }
    }

    public static EnergyStorage energyBuffer(Level level, BlockPos pos, @Nullable Direction hitFace) {
        if (level == null || pos == null || !level.isLoaded(pos)) return null;
        EnergyStorage buffer = findEnergyBuffer(hitFace, side -> energy(level, pos, side));
        if (buffer != null) return buffer;

        BlockPos mainPos = MekanismBoundingBlockInspector.mainPosition(level.getBlockEntity(pos));
        if (mainPos == null || mainPos.equals(pos) || !level.isLoaded(mainPos)) return null;
        return findEnergyBuffer(null, side -> energy(level, mainPos, side));
    }

    static EnergyStorage findEnergyBuffer(@Nullable Direction hitFace, Function<Direction, EnergyStorage> lookup) {
        if (hitFace != null) {
            EnergyStorage buffer = readEnergyBuffer(lookup, hitFace);
            if (buffer != null) return buffer;
        }
        EnergyStorage buffer = readEnergyBuffer(lookup, null);
        if (buffer != null) return buffer;
        for (Direction side : Direction.values()) {
            if (side == hitFace) continue;
            buffer = readEnergyBuffer(lookup, side);
            if (buffer != null) return buffer;
        }
        return null;
    }

    private static EnergyStorage readEnergyBuffer(
            Function<Direction, EnergyStorage> lookup,
            @Nullable Direction side
    ) {
        try {
            EnergyStorage buffer = lookup.apply(side);
            return buffer != null && buffer.getMaxEnergyStored() > 0 ? buffer : null;
        } catch (RuntimeException | LinkageError ignored) {
            return null;
        }
    }

    public static boolean hasAdjacentItemTarget(Level level, BlockPos pos, Direction side) {
        if (level == null || pos == null || side == null) return false;
        try {
            BlockPos adjPos = pos.relative(side);
            if (!level.isLoaded(adjPos) || level.isEmptyBlock(adjPos)) return false;
            ItemStorage adjStorage = item(level, adjPos, side.getOpposite());
            return adjStorage != null && adjStorage.getSlots() > 0;
        } catch (Throwable ignored) {
            return false;
        }
    }

    public static boolean hasAdjacentFluidTarget(Level level, BlockPos pos, Direction side) {
        if (level == null || pos == null || side == null) return false;
        try {
            BlockPos adjPos = pos.relative(side);
            if (!level.isLoaded(adjPos) || level.isEmptyBlock(adjPos)) return false;
            FluidStorage adjStorage = fluid(level, adjPos, side.getOpposite());
            return adjStorage != null && adjStorage.getTanks() > 0;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
