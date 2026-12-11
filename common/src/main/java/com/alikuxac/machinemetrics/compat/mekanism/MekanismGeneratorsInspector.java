package com.alikuxac.machinemetrics.compat.mekanism;

import com.alikuxac.machinemetrics.compat.CompatRegistry;
import com.alikuxac.machinemetrics.compat.Reflect;
import com.alikuxac.machinemetrics.telemetry.GeneratorData;

public final class MekanismGeneratorsInspector {
    private MekanismGeneratorsInspector() {}

    public static GeneratorData inspect(Object tile, String blockPath) {
        return inspect(tile, blockPath, false);
    }

    public static GeneratorData inspect(Object tile, String blockPath, boolean clientSide) {
        if (tile == null || blockPath == null) return null;
        GeneratorData.Kind kind = blockPath.startsWith("fission_reactor") ? GeneratorData.Kind.FISSION
                : blockPath.startsWith("fusion_reactor") || blockPath.equals("laser_focus_matrix") ? GeneratorData.Kind.FUSION
                : blockPath.startsWith("turbine_") ? GeneratorData.Kind.TURBINE : null;
        if (kind == null) return null;
        return CompatRegistry.runAdapter("mekanism.generators." + kind.name(),
                () -> inspectMultiblock(tile, kind, clientSide), null);
    }

    private static GeneratorData inspectMultiblock(Object tile, GeneratorData.Kind kind, boolean clientSide) {
        Object multiblock = call(tile, "getMultiblock");
        if (multiblock == null || !Boolean.TRUE.equals(call(multiblock, "isFormed"))) return null;
        if (clientSide && kind != GeneratorData.Kind.FISSION && !Boolean.TRUE.equals(call(tile, "isMaster"))) return null;

        long production = -1;
        boolean active;
        if (kind == GeneratorData.Kind.TURBINE) {
            if (clientSide) {
                Float rotation = Reflect.getFloatField(multiblock, "clientRotation");
                if (rotation == null) return null;
                active = rotation > 0.001f;
            } else {
                Long rate = Reflect.invokeLong(Reflect.findMethodHandle(multiblock.getClass(), "getProductionRate"), multiblock);
                if (rate == null) return null;
                production = rate;
                active = rate > 0;
            }
        } else {
            Object burning = call(multiblock, "isBurning");
            if (!(burning instanceof Boolean value)) return null;
            active = value;
            if (!clientSide && kind == GeneratorData.Kind.FUSION) {
                Long rate = Reflect.invokeLong(Reflect.findMethodHandleTyped(multiblock.getClass(),
                        new Class<?>[]{boolean.class, boolean.class}, "getPassiveGeneration"), multiblock, false, true);
                if (rate != null) production = rate;
            }
        }

        double temperature = -1;
        if (kind == GeneratorData.Kind.FUSION) {
            Object value = call(multiblock, "getLastPlasmaTemp");
            if (value instanceof Number number) temperature = number.doubleValue();
        } else if (!clientSide && kind == GeneratorData.Kind.FISSION) {
            Object capacitor = Reflect.getField(multiblock, "heatCapacitor");
            Object value = capacitor != null ? call(capacitor, "getTemperature") : null;
            if (value instanceof Number number) temperature = number.doubleValue();
        }

        long stored = -1;
        long capacity = -1;

        if (!clientSide && kind != GeneratorData.Kind.FISSION) {
            Object container = Reflect.getField(multiblock, "energyContainer");
            if (container != null) {
                Long amount = Reflect.invokeLong(Reflect.findMethodHandle(container.getClass(), "getEnergy"), container);
                Long maximum = Reflect.invokeLong(Reflect.findMethodHandle(container.getClass(), "getMaxEnergy"), container);
                if (amount != null) stored = amount;
                if (maximum != null) capacity = maximum;
            }
        }
        return new GeneratorData(kind, active, temperature, stored, capacity, production);
    }

    private static Object call(Object target, String name) {
        return Reflect.invokeSafe(Reflect.findMethodHandle(target.getClass(), name), target);
    }
}
