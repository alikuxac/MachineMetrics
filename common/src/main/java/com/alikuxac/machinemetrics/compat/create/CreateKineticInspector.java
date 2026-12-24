package com.alikuxac.machinemetrics.compat.create;

import com.alikuxac.machinemetrics.compat.Reflect;
import com.alikuxac.machinemetrics.compat.CompatRegistry;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.VarHandle;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.util.Optional;

public class CreateKineticInspector {

    public enum RotationDirection {
        CLOCKWISE("CW \u27F3"),
        COUNTER_CLOCKWISE("CCW \u27F2"),
        STATIONARY("\u2014");

        private final String label;
        RotationDirection(String label) { this.label = label; }
        public String getLabel() { return label; }

        public static RotationDirection fromSpeed(float rawSpeed) {
            if (Math.abs(rawSpeed) <= 0.001f) return STATIONARY;
            return rawSpeed > 0 ? CLOCKWISE : COUNTER_CLOCKWISE;
        }
    }

    public record KineticData(
            float speed,
            float stress,
            float capacity,
            float blockStress,
            float blockCapacity,
            boolean isOverstressed,
            RotationDirection direction
    ) {
        public boolean isEmpty() {
            return Math.abs(speed) <= 0.001f && Math.abs(capacity) <= 0.001f && Math.abs(stress) <= 0.001f && Math.abs(blockStress) <= 0.001f && !isOverstressed;
        }

        public float headroom() {
            return Math.max(0f, capacity - stress);
        }
    }

    private static Boolean createLoadedCache = null;
    private static Class<?> kineticBlockEntityClass = null;

    private static MethodHandle getSpeedMethod = null;
    private static MethodHandle calculateAddedStressCapacityMethod = null;
    private static MethodHandle calculateStressAppliedMethod = null;
    private static MethodHandle isOverStressedMethod = null;
    private static VarHandle networkCapacityField = null;
    private static VarHandle networkStressField = null;
    private static MethodHandle getRotationSpeedModifierMethod = null;

    public static boolean isCreateLoaded() {
        if (!CompatRegistry.isAdapterSupported("create.kinetic")) {
            return false;
        }
        if (createLoadedCache == null) {
            try {
                kineticBlockEntityClass = Class.forName("com.simibubi.create.content.kinetics.base.KineticBlockEntity");
                createLoadedCache = true;

                getSpeedMethod = Reflect.findMethodHandle(kineticBlockEntityClass, "getSpeed");
                calculateAddedStressCapacityMethod = Reflect.findMethodHandle(kineticBlockEntityClass,
                        "calculateAddedStressCapacity", "getStressCapacity", "getCapacity");
                calculateStressAppliedMethod = Reflect.findMethodHandle(kineticBlockEntityClass,
                        "calculateStressApplied", "getConsumptiveStress", "getStress");
                isOverStressedMethod = Reflect.findMethodHandle(kineticBlockEntityClass, "isOverStressed", "isOverstressed");
                networkCapacityField = Reflect.findFieldHandle(kineticBlockEntityClass, "capacity");
                networkStressField = Reflect.findFieldHandle(kineticBlockEntityClass, "stress");

                try {
                    getRotationSpeedModifierMethod = Reflect.findMethodHandleTyped(kineticBlockEntityClass,
                            new Class<?>[]{net.minecraft.core.Direction.class}, "getRotationSpeedModifier");
                } catch (Throwable ignored) {
                    getRotationSpeedModifierMethod = Reflect.findMethodHandle(kineticBlockEntityClass, "getRotationSpeedModifier");
                }

            } catch (Throwable e) {
                createLoadedCache = false;
            }
        }
        return createLoadedCache;
    }

    private static Float invokeFloat(MethodHandle method, Object target) {
        return Reflect.invokeFloat(method, target);
    }

    public static Optional<KineticData> inspectKinetic(Level level, BlockPos pos) {
        return inspectKinetic(level, pos, null);
    }

    public static Optional<KineticData> inspectKinetic(Level level, BlockPos pos, net.minecraft.core.Direction hitFace) {
        return CompatRegistry.runAdapter("create.kinetic", () -> inspectKineticInternal(level, pos, hitFace), Optional.empty());
    }

    private static Optional<KineticData> inspectKineticInternal(Level level, BlockPos pos, net.minecraft.core.Direction hitFace) {
        if (level == null || pos == null || !isCreateLoaded() || kineticBlockEntityClass == null) {
            return Optional.empty();
        }

        try {
            BlockEntity be = level.getBlockEntity(pos);
            if (be == null || !kineticBlockEntityClass.isInstance(be)) {
                return Optional.empty();
            }

            Float rawSpeedObj = invokeFloat(getSpeedMethod, be);
            float baseSpeed = rawSpeedObj != null ? rawSpeedObj : 0f;

            float effectiveSpeed = baseSpeed;
            if (hitFace != null && getRotationSpeedModifierMethod != null) {
                try {
                    Object modObj = Reflect.invokeSafe(getRotationSpeedModifierMethod, be, hitFace);
                    if (modObj instanceof Number mod) {
                        float modifier = mod.floatValue();
                        if (modifier != 0f) {
                            effectiveSpeed = baseSpeed * modifier;
                        }
                    }
                } catch (Throwable ignored) {}
            }

            float speed = Math.abs(effectiveSpeed);
            RotationDirection direction = RotationDirection.fromSpeed(effectiveSpeed);

            Object netCapacity = Reflect.readField(networkCapacityField, be);
            Object netStress = Reflect.readField(networkStressField, be);
            float finalCapacity = netCapacity instanceof Number n ? n.floatValue() : 0f;
            float finalStress = netStress instanceof Number n ? n.floatValue() : 0f;

            Float blockAddedCapObj = invokeFloat(calculateAddedStressCapacityMethod, be);
            float blockAddedCap = blockAddedCapObj != null ? Math.abs(blockAddedCapObj) : 0f;

            Float blockAppliedStressObj = invokeFloat(calculateStressAppliedMethod, be);
            float blockAppliedStress = blockAppliedStressObj != null ? Math.abs(blockAppliedStressObj) : 0f;

            boolean isOverstressed = false;
            if (isOverStressedMethod != null) {
                Object overObj = Reflect.invokeSafe(isOverStressedMethod, be);
                if (overObj instanceof Boolean b) {
                    isOverstressed = b;
                }
            } else if (finalCapacity > 0f && finalStress > finalCapacity) {
                isOverstressed = true;
            }

            float currentBlockStressImpact = blockAppliedStress * speed;
            float currentBlockCapacityImpact = blockAddedCap * speed;

            KineticData data = new KineticData(speed, finalStress, finalCapacity, currentBlockStressImpact, currentBlockCapacityImpact, isOverstressed, direction);
            return data.isEmpty() ? Optional.empty() : Optional.of(data);
        } catch (Throwable ignored) {
            return Optional.empty();
        }
    }
}
