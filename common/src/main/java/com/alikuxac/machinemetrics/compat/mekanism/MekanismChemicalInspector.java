package com.alikuxac.machinemetrics.compat.mekanism;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import java.util.Optional;

/** Chemical telemetry is disabled until Mekanism supports Minecraft 26.1.2. */
public final class MekanismChemicalInspector {
    private MekanismChemicalInspector() {}

    public record ChemicalMetricData(String chemicalName, String translationKey, long amount, long capacity) {
        public boolean isEmpty() { return amount <= 0 || chemicalName == null || chemicalName.isEmpty(); }
        public boolean hasCapacity() { return capacity > 0; }
    }

    public static boolean isMekanismLoaded() { return false; }

    public static Optional<ChemicalMetricData> inspectChemicals(Level level, BlockPos pos, Direction side) {
        return Optional.empty();
    }

    public static boolean hasAdjacentChemicalTarget(Level level, BlockPos pos, Direction side) {
        return false;
    }
}
