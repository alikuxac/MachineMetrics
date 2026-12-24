package com.alikuxac.machinemetrics.telemetry;

import com.alikuxac.machinemetrics.platform.storage.EnergyStorage;
import com.alikuxac.machinemetrics.platform.storage.FluidStorage;
import com.alikuxac.machinemetrics.platform.storage.ItemStorage;
import com.alikuxac.machinemetrics.platform.storage.StorageAccess;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;


public final class DirectionalCapabilityScanner {

    public record TargetedResult(
            Direction face,
            DirectionalIo io,
            TelemetryData.BottleneckState state,
            float throughput
    ) {
        public static final TargetedResult NONE = new TargetedResult(null, DirectionalIo.NONE, TelemetryData.BottleneckState.IDLE, 0.0f);
    }

    private DirectionalCapabilityScanner() {}

    public static TargetedResult scan(
            Level level,
            BlockPos pos,
            Direction hitFace,
            BlockEntity be,
            float itemRate,
            float fluidRate,
            float chemicalRate,
            long currentItems,
            long maxItems,
            long currentFluid,
            long maxFluid,
            long currentEnergy,
            long maxEnergy
    ) {
        if (level == null || pos == null || hitFace == null) {
            return TargetedResult.NONE;
        }

        ItemStorage itemStorage = StorageAccess.item(level, pos, hitFace);
        FluidStorage fluidStorage = StorageAccess.fluid(level, pos, hitFace);
        EnergyStorage energyStorage = StorageAccess.energy(level, pos, hitFace);

        boolean hasItem = itemStorage != null && itemStorage.getSlots() > 0;
        boolean hasFluid = fluidStorage != null && fluidStorage.getTanks() > 0;
        boolean hasEnergy = energyStorage != null && energyStorage.getMaxEnergyStored() > 0;

        if (!hasItem && !hasFluid && !hasEnergy) {
            return TargetedResult.NONE;
        }

        boolean canIn = false;
        boolean canOut = false;

        if (be instanceof WorldlyContainer worldly) {
            int[] slots = worldly.getSlotsForFace(hitFace);
            if (slots != null && slots.length > 0) {
                for (int slot : slots) {
                    if (worldly.canTakeItemThroughFace(slot, ItemStack.EMPTY, hitFace)) {
                        canOut = true;
                    }
                    if (worldly.canPlaceItemThroughFace(slot, ItemStack.EMPTY, hitFace)) {
                        canIn = true;
                    }
                }
            }
        } else if (hasItem) {
            if (itemStorage.canInsert()) canIn = true;
            if (itemStorage.canExtract()) canOut = true;
        }

        if (hasFluid) {
            if (fluidStorage.canFill()) canIn = true;
            if (fluidStorage.canDrain()) canOut = true;
        }

        if (hasEnergy) {
            if (energyStorage.canReceive()) canIn = true;
            if (energyStorage.canExtract()) canOut = true;
        }

        float totalFaceThroughput = itemRate + fluidRate + chemicalRate;

        DirectionalIo io;
        if (canIn && canOut) {
            io = DirectionalIo.BIDIRECTIONAL;
        } else if (canIn) {
            io = DirectionalIo.INPUT;
        } else if (canOut) {
            io = DirectionalIo.OUTPUT;
        } else {
            return TargetedResult.NONE;
        }

        TelemetryData.BottleneckState state;
        if (totalFaceThroughput > 0.001f) {
            state = TelemetryData.BottleneckState.OPTIMAL;
        } else {
            switch (io) {
                case INPUT -> {
                    boolean isEmpty = (hasItem && currentItems == 0)
                            || (hasFluid && currentFluid == 0)
                            || (hasEnergy && currentEnergy == 0);
                    state = isEmpty ? TelemetryData.BottleneckState.STARVED : TelemetryData.BottleneckState.IDLE;
                }
                case OUTPUT -> {
                    boolean isClogged = (hasItem && maxItems > 0 && ((float) currentItems / maxItems) > 0.90f)
                            || (hasFluid && maxFluid > 0 && ((float) currentFluid / maxFluid) > 0.90f);
                    state = isClogged ? TelemetryData.BottleneckState.CLOGGED : TelemetryData.BottleneckState.IDLE;
                }
                case BIDIRECTIONAL -> {
                    boolean isClogged = (hasItem && maxItems > 0 && ((float) currentItems / maxItems) > 0.90f)
                            || (hasFluid && maxFluid > 0 && ((float) currentFluid / maxFluid) > 0.90f);
                    if (isClogged) {
                        state = TelemetryData.BottleneckState.CLOGGED;
                    } else {
                        state = TelemetryData.BottleneckState.IDLE;
                    }
                }
                default -> state = TelemetryData.BottleneckState.IDLE;
            }
        }

        return new TargetedResult(hitFace, io, state, totalFaceThroughput);
    }

}
