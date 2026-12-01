package com.alikuxac.machinemetrics.compat.mekanism;

import com.alikuxac.machinemetrics.compat.CompatRegistry;
import com.alikuxac.machinemetrics.compat.Reflect;
import mekanism.api.heat.IHeatHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.VarHandle;

public final class MekanismHeatInspector {

    public record HeatMetrics(long heatEnergy, boolean available) {
        public static final HeatMetrics EMPTY = new HeatMetrics(0L, false);
    }

    private static volatile boolean capabilityResolved;
    private static Object heatCapability;
    private static volatile boolean capabilityMethodResolved;
    private static MethodHandle getCapabilityMethod;

    private MekanismHeatInspector() {
    }

    public static HeatMetrics inspect(Level level, BlockPos pos, Direction side, BlockEntity blockEntity) {
        return CompatRegistry.runAdapter("mekanism.heat", () -> inspectInternal(level, pos, side, blockEntity), HeatMetrics.EMPTY);
    }

    private static HeatMetrics inspectInternal(Level level, BlockPos pos, Direction side, BlockEntity blockEntity) {
        IHeatHandler handler = blockEntity instanceof IHeatHandler heatHandler ? heatHandler : queryCapability(level, pos, side);
        if (handler == null) {
            return HeatMetrics.EMPTY;
        }

        int count = handler.getHeatCapacitorCount();
        if (count <= 0) {
            return HeatMetrics.EMPTY;
        }
        double totalHeat = 0.0;
        for (int i = 0; i < count; i++) {
            totalHeat += handler.getTemperature(i) * handler.getHeatCapacity(i);
        }
        if (!Double.isFinite(totalHeat) || totalHeat <= 0.0) {
            return new HeatMetrics(0L, true);
        }
        return new HeatMetrics(totalHeat >= Long.MAX_VALUE ? Long.MAX_VALUE : Math.round(totalHeat), true);
    }

    private static IHeatHandler queryCapability(Level level, BlockPos pos, Direction side) {
        if (level == null || pos == null) {
            return null;
        }
        Object capability = resolveHeatCapability();
        if (capability == null) {
            return null;
        }
        MethodHandle method = getCapabilityMethod();
        Object result = Reflect.invokeSafe(method, level, capability, pos, side);
        return result instanceof IHeatHandler handler ? handler : null;
    }

    private static Object resolveHeatCapability() {
        if (!capabilityResolved) {
            synchronized (MekanismHeatInspector.class) {
                if (!capabilityResolved) {
                    try {
                        Class<?> capabilities = Class.forName("mekanism.common.capabilities.Capabilities", false,
                                MekanismHeatInspector.class.getClassLoader());
                        VarHandle heat = Reflect.findFieldHandle(capabilities, "HEAT");
                        Object holder = Reflect.readField(heat, null);
                        if (holder != null) {
                            Object block = Reflect.invokeSafe(Reflect.findMethodHandle(holder.getClass(), "block"), holder);
                            heatCapability = block != null ? block : holder;
                        }
                    } catch (Throwable ignored) {
                        heatCapability = null;
                    } finally {
                        capabilityResolved = true;
                    }
                }
            }
        }
        return heatCapability;
    }

    private static MethodHandle getCapabilityMethod() {
        if (!capabilityMethodResolved) {
            synchronized (MekanismHeatInspector.class) {
                if (!capabilityMethodResolved) {
                    getCapabilityMethod = Reflect.findMethodMatching(Level.class, 3, 1, BlockPos.class, "getCapability");
                    capabilityMethodResolved = true;
                }
            }
        }
        return getCapabilityMethod;
    }
}
