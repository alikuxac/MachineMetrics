package com.alikuxac.machinemetrics.forge.platform;

import com.alikuxac.machinemetrics.platform.config.ConfigReload;
import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import net.minecraftforge.common.ForgeConfigSpec;
import net.minecraftforge.fml.ModContainer;
import net.minecraftforge.fml.config.LoadedConfigFixture;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.fml.loading.FMLConfig;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.mockito.Mockito.*;

public final class ForgeConfigReloadTest {
    public static void main(String[] args) throws Exception {
        Path directory = Files.createTempDirectory("mm-forge-config-reload");
        FMLPaths.loadAbsolutePaths(directory);
        FMLConfig.load();
        ModContainer container = mock(ModContainer.class);
        ForgeConfigReload.install(container);
        Fixture own = fixture(directory.resolve("world/serverconfig/machinemetrics-server.toml"), "machinemetrics", ModConfig.Type.SERVER);
        Fixture client = fixture(directory.resolve("config/machinemetrics-client.toml"), "machinemetrics", ModConfig.Type.CLIENT);
        Fixture other = fixture(directory.resolve("config/humannature-client.toml"), "humannature", ModConfig.Type.CLIENT);
        check(own.value.get() == 1 && client.value.get() == 1 && other.value.get() == 1, "cache initial values");
        Files.writeString(own.path, "value = 7\n");
        Files.writeString(client.path, "value = 9\n");
        Files.writeString(other.path, "value = 6\n");
        ConfigReload.reloadServer();
        ConfigReload.reloadClient();
        check(own.value.get() == 7, "server reload must read the active world's file");
        check(client.value.get() == 9, "client reload must invalidate cached values");
        check(other.value.get() == 1, "another mod's config must stay loaded and unchanged");
        check(own.spec.isLoaded() && client.spec.isLoaded(), "reload must keep specs loaded");
        verify(container, times(2)).dispatchConfigEvent(any());

        Files.writeString(client.path, "value = [broken\n");
        try {
            ConfigReload.reloadClient();
            throw new AssertionError("malformed TOML must report failure");
        } catch (RuntimeException expected) {
            check(client.value.get() == 9 && client.spec.isLoaded(), "failed reload must preserve loaded values");
        }
        check(Files.readString(client.path).contains("broken"), "failed reload must not overwrite the file");
        Files.writeString(client.path, "value = 999\n");
        ConfigReload.reloadClient();
        check(client.value.get() == 10, "out-of-range values must use loader correction");
        client.value.set(4);
        client.spec.save();
        check(Files.readString(client.path).contains("4"), "saving must retain the active path");
        own.data.close();
        client.data.close();
        other.data.close();
        System.out.println("ForgeConfigReloadTest passed");
    }

    private static Fixture fixture(Path path, String modId, ModConfig.Type type) throws Exception {
        Files.createDirectories(path.getParent());
        Files.writeString(path, "value = 1\n");
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        ForgeConfigSpec.IntValue value = builder.defineInRange("value", 1, 0, 10);
        ForgeConfigSpec spec = builder.build();
        CommentedFileConfig data = CommentedFileConfig.builder(path).sync().autosave().build();
        data.load();
        spec.correct(data);
        ModContainer container = mock(ModContainer.class);
        when(container.getModId()).thenReturn(modId);
        LoadedConfigFixture.create(type, spec, container, path.getFileName().toString(), data);
        return new Fixture(path, data, spec, value);
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }

    private record Fixture(Path path, CommentedFileConfig data, ForgeConfigSpec spec, ForgeConfigSpec.IntValue value) {}
}
