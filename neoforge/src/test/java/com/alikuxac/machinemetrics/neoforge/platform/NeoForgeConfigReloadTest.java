package com.alikuxac.machinemetrics.neoforge.platform;

import com.alikuxac.machinemetrics.platform.config.ConfigReload;
import com.electronwill.nightconfig.core.concurrent.SynchronizedConfig;
import com.electronwill.nightconfig.toml.TomlFormat;
import net.neoforged.bus.api.BusBuilder;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.LoadedConfigFixture;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.IModBusEvent;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.fml.loading.FMLPaths;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.concurrent.atomic.AtomicInteger;

import static org.mockito.Mockito.*;

public final class NeoForgeConfigReloadTest {
    public static void main(String[] args) throws Exception {
        Path directory = Files.createTempDirectory("mm-config-reload");
        FMLPaths.loadAbsolutePaths(directory);
        IEventBus bus = BusBuilder.builder().markerType(IModBusEvent.class).build();
        ModContainer container = mock(ModContainer.class, CALLS_REAL_METHODS);
        when(container.getEventBus()).thenReturn(bus);
        AtomicInteger reloads = new AtomicInteger();
        bus.addListener((ModConfigEvent.Reloading event) -> reloads.incrementAndGet());
        NeoForgeConfigReload.install(bus, container);

        Fixture own = fixture(directory.resolve("world/serverconfig/machinemetrics-server.toml"), "machinemetrics", ModConfig.Type.SERVER, bus);
        Fixture client = fixture(directory.resolve("config/machinemetrics-client.toml"), "machinemetrics", ModConfig.Type.CLIENT, bus);
        Fixture other = fixture(directory.resolve("config/humannature-client.toml"), "humannature", ModConfig.Type.CLIENT, bus);
        bus.post(new ModConfigEvent.Loading(own.config));
        bus.post(new ModConfigEvent.Loading(client.config));
        bus.post(new ModConfigEvent.Loading(other.config));
        check(own.value.get() == 1 && client.value.get() == 1 && other.value.get() == 1, "cache initial values");
        Files.writeString(own.path, "value = 7\n");
        Files.writeString(client.path, "value = 9\n");
        Files.writeString(other.path, "value = 6\n");

        ConfigReload.reloadServer();
        ConfigReload.reloadClient();
        check(own.value.get() == 7, "server reload must read the active world's file");
        check(client.value.get() == 9, "client reload must invalidate cached values");
        check(other.value.get() == 1, "another mod's config must stay readable and unchanged");
        check(own.spec.isLoaded() && client.spec.isLoaded(), "reload must keep specs loaded");
        check(reloads.get() == 2, "reload must notify only Machine Metrics configs");

        Files.writeString(client.path, "value = [broken\n");
        try {
            ConfigReload.reloadClient();
            throw new AssertionError("malformed TOML must report failure");
        } catch (RuntimeException expected) {
            check(client.value.get() == 9 && client.spec.isLoaded(), "failed reload must preserve the loaded config");
        }
        check(Files.readString(client.path).contains("broken"), "failed reload must not overwrite the file");
        Files.writeString(client.path, "value = 999\n");
        ConfigReload.reloadClient();
        check(client.value.get() == 10, "out-of-range values must use loader correction");
        client.value.set(4);
        client.spec.save();
        check(Files.readString(client.path).contains("4"), "saving must retain the original loaded file");
        bus.post(new ModConfigEvent.Unloading(own.config));
        int beforeUnload = reloads.get();
        Files.writeString(own.path, "value = [broken\n");
        ConfigReload.reloadServer();
        check(reloads.get() == beforeUnload, "unloaded world configs must be skipped");
        System.out.println("NeoForgeConfigReloadTest passed");
    }

    private static Fixture fixture(Path path, String modId, ModConfig.Type type, IEventBus bus) throws Exception {
        Files.createDirectories(path.getParent());
        Files.writeString(path, "value = 1\n");
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        ModConfigSpec.IntValue value = builder.defineInRange("value", 1, 0, 10);
        ModConfigSpec spec = builder.build();
        SynchronizedConfig data = new SynchronizedConfig(TomlFormat.instance(), HashMap::new);
        data.set("value", 1);
        spec.correct(data);
        ModContainer container = mock(ModContainer.class, CALLS_REAL_METHODS);
        when(container.getModId()).thenReturn(modId);
        when(container.getEventBus()).thenReturn(bus);
        ModConfig config = LoadedConfigFixture.create(type, spec, container, path, data);
        return new Fixture(path, config, spec, value);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private record Fixture(Path path, ModConfig config, ModConfigSpec spec, ModConfigSpec.IntValue value) {}
}
