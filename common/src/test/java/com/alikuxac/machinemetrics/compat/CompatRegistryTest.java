package com.alikuxac.machinemetrics.compat;

import java.lang.invoke.MethodHandle;

public final class CompatRegistryTest {
    public static void main(String[] args) {
        int[] unsupportedCalls = {0};
        for (String id : new String[]{"create.kinetic", "mekanism.chemical", "mekanism.heat",
                "mekanism.generators.FUSION", "mekanism.bounding-block", "mekanism.transporter",
                "thermal", "gtceu", "machine.recipe.mekanism"}) {
            String result = CompatRegistry.runAdapter(id, () -> {
                unsupportedCalls[0]++;
                return "invoked";
            }, "disabled");
            check("disabled".equals(result), "unsupported adapters must be inert on 26.1.2");
        }
        check(unsupportedCalls[0] == 0, "unsupported adapter suppliers must never run");
        check(!com.alikuxac.machinemetrics.compat.create.CreateKineticInspector.isCreateLoaded(),
                "unsupported Create controls must stay hidden even with a matching class present");
        check(!com.alikuxac.machinemetrics.compat.mekanism.MekanismChemicalInspector.isMekanismLoaded(),
                "Mekanism must stay disabled without linking its API");
        check(!com.alikuxac.machinemetrics.compat.kubejs.KubeJsBridge.isAvailable(),
                "the unported KubeJS plugin must not install hooks");
        int[] calls = {0};
        String first = CompatRegistry.runAdapter("compat-registry-test", () -> {
            calls[0]++;
            throw new IllegalStateException("broken adapter");
        }, "fallback");
        check("fallback".equals(first), "a failing adapter must return its fallback");

        String second = CompatRegistry.runAdapter("compat-registry-test", () -> {
            calls[0]++;
            return "unexpected";
        }, "fallback");
        check("fallback".equals(second), "a disabled adapter must keep returning its fallback");
        check(calls[0] == 1, "a disabled adapter must not be called again");

        String healthy = CompatRegistry.runAdapter("compat-registry-healthy-test", () -> "ok", "fallback");
        check("ok".equals(healthy), "one failed adapter must not disable other adapters");

        MethodHandle failingMethod = Reflect.findMethodHandle(FailingAdapter.class, "fail");
        String reflectiveFailure = CompatRegistry.runAdapter("compat-registry-reflection-test", () -> {
            Reflect.invokeSafe(failingMethod, new FailingAdapter());
            return "swallowed";
        }, "fallback");
        check("fallback".equals(reflectiveFailure), "a swallowed reflective failure must trip its adapter");
        System.out.println("CompatRegistry regression checks passed");
    }

    private static final class FailingAdapter {
        private String fail() {
            throw new IllegalStateException("broken external API");
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
