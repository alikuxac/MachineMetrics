package com.alikuxac.machinemetrics.platform.config;

public final class ConfigReloadTest {
    public static void main(String[] args) {
        RuntimeException failure = new IllegalStateException("Invalid TOML");
        ConfigReload.setHandler(new ConfigReload.Handler() {
            @Override public void reloadClient() { throw failure; }
            @Override public void reloadServer() { throw failure; }
        });
        expectFailure(ConfigReload::reloadClient, failure);
        expectFailure(ConfigReload::reloadServer, failure);
        ConfigReload.setHandler(null);
        System.out.println("ConfigReloadTest passed");
    }

    private static void expectFailure(Runnable reload, RuntimeException expected) {
        try {
            reload.run();
        } catch (RuntimeException actual) {
            if (actual == expected) return;
            throw new AssertionError("Reload must preserve the original failure", actual);
        }
        throw new AssertionError("Reload must report failure instead of silently succeeding");
    }
}
