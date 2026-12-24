package com.alikuxac.machinemetrics.compat;

import com.alikuxac.machinemetrics.compat.oritech.OritechInspector;
import net.minecraft.core.BlockPos;

public final class OritechInspectorTest {
    public static void main(String[] args) {
        Machine machine = new Machine();
        var server = OritechInspector.inspect(machine, false);
        check(server.recognized() && server.active(), "Oritech machines must expose their public working state");
        check(server.energyAvailable() && server.energyStored() == 4_000_000_000L
                        && server.energyCapacity() == 8_000_000_000L,
                "Oritech's long energy API must preserve buffers larger than signed-int FE capabilities");
        check(server.recipeData() != null && server.recipeData().progress() == 25
                        && server.recipeData().maxProgress() == 50,
                "recipe ticks must include speed upgrades without truncating normalized getProgress() to zero");

        var local = OritechInspector.inspect(machine, true);
        check(local.recognized() && local.active() && !local.energyAvailable() && local.recipeData() == null,
                "client-only Oritech must keep synced activity and omit GUI-only energy and recipe data");
        check(machine.energyReads == 1 && machine.durationReads == 1 && machine.progress.reads == 1,
                "client sampling must not call GUI-only energy, duration or progress getters");

        machine.active = false;
        check(!OritechInspector.inspect(machine, false).active(), "working state must follow the next public API reading");
        machine.storage.fail = true;
        var failedEnergy = OritechInspector.inspect(machine, false);
        check(!failedEnergy.energyAvailable() && failedEnergy.recipeData() != null,
                "a faulty energy backend must not discard independent recipe telemetry");
        machine.storage.fail = false;
        check(OritechInspector.inspect(machine, false).energyAvailable(),
                "transient Oritech failures must recover without disabling support for the session");
        machine.progress.fail = true;
        var failedProgress = OritechInspector.inspect(machine, false);
        check(failedProgress.energyAvailable() && failedProgress.recipeData() == null,
                "an unavailable ProgressStorage must not discard independent energy telemetry");
        machine.progress.fail = false;
        check(OritechInspector.inspect(machine, false).recipeData() != null,
                "progress reads must recover on the next inspection");
        machine.duration = 0;
        check(OritechInspector.inspect(machine, false).recipeData() == null,
                "idle dummy recipes must not invent progress");
        machine.duration = 100;
        machine.speed = Float.NaN;
        check(OritechInspector.inspect(machine, false).recipeData() == null,
                "invalid recipe duration multipliers must stay unavailable");
        check(!OritechInspector.inspect(new Object(), false).recognized(),
                "unrelated objects must not become Oritech machines");
        check(!OritechInspector.inspect(null, false).recognized(), "missing Oritech block entities must stay unavailable");
        check(!OritechInspector.inspect(new Addon(), false).recognized(),
                "addons must not call their unsafe private cached-controller implementation");
        check(OritechInspector.shouldUseEnergyBufferFallback(new Battery()),
                "battery-like Oritech blocks without recipe APIs must retain FE capability telemetry");
        check(OritechInspector.shouldUseEnergyBufferFallback(new PassiveGenerator()),
                "passive generator blocks without recipe APIs must retain FE capability telemetry");
        check(!OritechInspector.shouldUseEnergyBufferFallback(new Addon()),
                "Oritech controller addons must bypass the unsafe FE capability backend");
        check(!OritechInspector.shouldUseEnergyBufferFallback(machine),
                "Oritech machines must read energy from their public machine API");
        machine.duration = 100;
        machine.speed = 0.5f;
        machine.active = true;
        Addon addon = new Addon();
        check(OritechInspector.resolveController(machine, pos -> null) == machine,
                "machines must remain their own telemetry controller");
        check(OritechInspector.resolveController(addon, pos -> machine) == machine,
                "an addon must resolve its public controller position");
        var addonServer = OritechInspector.inspectTarget(addon, pos -> machine, false);
        check(addonServer.energyAvailable() && addonServer.recipeData() != null,
                "server sampling through an addon must use its linked machine");
        var addonClient = OritechInspector.inspectTarget(addon, pos -> machine, true);
        check(addonClient.active() && !addonClient.energyAvailable() && addonClient.recipeData() == null,
                "client addon sampling must honor Oritech's sync limits");
        check(OritechInspector.resolveController(addon, pos -> null) == null,
                "missing controllers must stay unavailable");
        check(OritechInspector.resolveController(addon, pos -> addon) == null,
                "self-linked addons must stay unavailable");
        check(OritechInspector.resolveController(addon, pos -> new Object()) == null,
                "wrong controller types must stay unavailable");
        check(OritechInspector.resolveController(addon,
                        pos -> { throw new IllegalStateException("unloaded controller"); }) == null,
                "a failed controller lookup must not escape inspection");
        System.out.println("Oritech public API compatibility checks passed");
    }

    public static final class Machine {
        public final ProgressStorage progress = new ProgressStorage();
        private int duration = 100;
        private float speed = 0.5f;
        private boolean active = true;
        private final Energy storage = new Energy();
        private int energyReads;
        private int durationReads;

        public Energy getEnergyStorage() { energyReads++; return storage; }
        public boolean isActivelyWorking() { return active; }
        public int getRecipeDuration() { durationReads++; return duration; }
        public float getSpeedMultiplier() { return speed; }
        public float getProgress() { return progress.get() / (duration * speed); }
    }

    public static final class ProgressStorage {
        private int reads;
        private boolean fail;

        public int get() {
            reads++;
            if (fail) throw new IllegalStateException("progress temporarily unavailable");
            return 25;
        }
    }

    public static final class Energy {
        private boolean fail;

        public long getAmountAsLong() {
            if (fail) {
                throw new ClassCastException("EnergyAcceptorAddonBlockEntity cannot be cast to MachineAddonController");
            }
            return 4_000_000_000L;
        }
        public long getCapacityAsLong() { return 8_000_000_000L; }
    }

    public static final class Addon {
        public BlockPos getControllerPos() { return BlockPos.ZERO; }
        private Object getCachedController() { throw new AssertionError("unsafe addon controller must never be called"); }
    }

    public static final class Battery {
        public Energy getEnergyLookup(net.minecraft.core.Direction side) { return new Energy(); }
    }

    public static final class PassiveGenerator {
        public Energy getEnergyLookup(net.minecraft.core.Direction side) { return new Energy(); }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
