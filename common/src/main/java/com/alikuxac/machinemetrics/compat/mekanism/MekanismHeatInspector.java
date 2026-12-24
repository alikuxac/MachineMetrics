package com.alikuxac.machinemetrics.compat.mekanism;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

/** Heat telemetry is disabled until Mekanism supports Minecraft 26.1.2. */
public final class MekanismHeatInspector {
    private MekanismHeatInspector() {}

    public record HeatMetrics(long heatEnergy, boolean available) {
        public static final HeatMetrics EMPTY = new HeatMetrics(0L, false);
    }

    public static HeatMetrics inspect(Level level, BlockPos pos, Direction side, BlockEntity blockEntity) {
        return HeatMetrics.EMPTY;
    }
}
