package com.alikuxac.machinemetrics.compat.oritech;

import com.alikuxac.machinemetrics.compat.GenericCompatInspector;
import com.alikuxac.machinemetrics.telemetry.RecipeData;
import net.minecraft.core.BlockPos;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.function.Function;

public final class OritechInspector {
    private static final int MAX_RECIPE_TICKS = Integer.MAX_VALUE;

    private OritechInspector() {
    }

    public static GenericCompatInspector.Metrics inspect(Object machine, boolean clientSide) {
        if (!isMachine(machine)) return GenericCompatInspector.Metrics.EMPTY;

        Object activeValue = invoke(machine, "isActivelyWorking");
        boolean active = activeValue instanceof Boolean value && value;
        if (clientSide) {
            return new GenericCompatInspector.Metrics(0L, 0L, false, active, true, null);
        }

        long energyStored = 0L;
        long energyCapacity = 0L;
        boolean energyAvailable = false;
        Object energy = invoke(machine, "getEnergyStorage");
        Long amount = readLong(energy, "getAmount");
        Long capacity = readLong(energy, "getCapacity");
        if (amount != null && capacity != null && capacity >= 0) {
            energyStored = Math.max(0L, Math.min(amount, capacity));
            energyCapacity = capacity;
            energyAvailable = true;
        }

        RecipeData recipe = readRecipe(machine, active);
        return new GenericCompatInspector.Metrics(
                energyStored,
                energyCapacity,
                energyAvailable,
                active,
                true,
                recipe);
    }

    public static GenericCompatInspector.Metrics inspectTarget(
            Object tile,
            Function<BlockPos, Object> loadedLookup,
            boolean clientSide
    ) {
        return inspect(resolveController(tile, loadedLookup), clientSide);
    }

    public static boolean shouldUseEnergyBufferFallback(Object tile) {
        return tile != null && !isMachine(tile) && !hasCachedControllerAccessor(tile.getClass());
    }

    public static Object resolveController(Object tile, Function<BlockPos, Object> loadedLookup) {
        if (tile == null || loadedLookup == null) return null;
        if (isMachine(tile)) return tile;

        Object controllerPos = invoke(tile, "getControllerPos");
        if (!(controllerPos instanceof BlockPos pos)) return null;
        Object controller;
        try {
            controller = loadedLookup.apply(pos);
        } catch (Throwable ignored) {
            return null;
        }
        return controller != tile && isMachine(controller) ? controller : null;
    }

    private static boolean isMachine(Object tile) {
        if (tile == null) return false;
        return hasPublicNoArgMethod(tile.getClass(), "isActivelyWorking")
                && hasPublicNoArgMethod(tile.getClass(), "getEnergyStorage")
                && hasPublicNoArgMethod(tile.getClass(), "getRecipeDuration")
                && hasPublicNoArgMethod(tile.getClass(), "getSpeedMultiplier")
                && hasPublicField(tile.getClass(), "progress");
    }

    private static RecipeData readRecipe(Object machine, boolean active) {
        Integer progress = readIntField(machine, "progress");
        Object durationValue = invoke(machine, "getRecipeDuration");
        Object speedValue = invoke(machine, "getSpeedMultiplier");
        if (progress == null || !(durationValue instanceof Number duration)
                || !(speedValue instanceof Number speed)) {
            return null;
        }

        double maxTicksValue = duration.doubleValue() * speed.doubleValue();
        if (!Double.isFinite(maxTicksValue) || maxTicksValue <= 0.0 || progress < 0) {
            return null;
        }
        int maxTicks = (int) Math.max(1L, Math.min(MAX_RECIPE_TICKS, (long) Math.ceil(maxTicksValue)));
        return new RecipeData(Math.min(progress, maxTicks), maxTicks, active, RecipeData.StallReason.NONE);
    }

    private static Long readLong(Object target, String methodName) {
        Object value = invoke(target, methodName);
        return value instanceof Number number ? number.longValue() : null;
    }

    private static Integer readIntField(Object target, String fieldName) {
        if (target == null) return null;
        try {
            Field field = target.getClass().getField(fieldName);
            Object value = field.get(target);
            return value instanceof Number number ? number.intValue() : null;
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static Object invoke(Object target, String methodName) {
        if (target == null) return null;
        try {
            Method method = target.getClass().getMethod(methodName);
            return method.invoke(target);
        } catch (Throwable ignored) {
            return null;
        }
    }

    private static boolean hasPublicNoArgMethod(Class<?> type, String methodName) {
        try {
            type.getMethod(methodName);
            return true;
        } catch (NoSuchMethodException ignored) {
            return false;
        }
    }

    private static boolean hasPublicField(Class<?> type, String fieldName) {
        try {
            type.getField(fieldName);
            return true;
        } catch (NoSuchFieldException ignored) {
            return false;
        }
    }

    private static boolean hasCachedControllerAccessor(Class<?> type) {
        for (Class<?> current = type; current != null; current = current.getSuperclass()) {
            for (Method method : current.getDeclaredMethods()) {
                if ("getCachedController".equals(method.getName())) return true;
            }
        }
        return false;
    }
}
