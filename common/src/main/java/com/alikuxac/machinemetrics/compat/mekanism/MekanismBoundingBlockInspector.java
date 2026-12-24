package com.alikuxac.machinemetrics.compat.mekanism;

import com.alikuxac.machinemetrics.compat.CompatRegistry;
import com.alikuxac.machinemetrics.compat.Reflect;
import net.minecraft.core.BlockPos;

public final class MekanismBoundingBlockInspector {
    private MekanismBoundingBlockInspector() {
    }

    public static BlockPos mainPosition(Object blockEntity) {
        if (blockEntity == null
                || !blockEntity.getClass().getName().equals("mekanism.common.tile.TileEntityBoundingBlock")) {
            return null;
        }
        return CompatRegistry.runAdapter("mekanism.bounding-block", () -> {
            Object initialized = Reflect.invokeSafe(
                    Reflect.findMethodHandle(blockEntity.getClass(), "hasReceivedCoords"), blockEntity);
            if (Boolean.FALSE.equals(initialized)) {
                return null;
            }
            Object mainPos = Reflect.invokeSafe(
                    Reflect.findMethodHandle(blockEntity.getClass(), "getMainPos"), blockEntity);
            Object ownPos = Reflect.invokeSafe(
                    Reflect.findMethodHandle(blockEntity.getClass(), "getBlockPos"), blockEntity);
            return mainPos instanceof BlockPos pos && !pos.equals(ownPos) ? pos : null;
        }, null);
    }
}
