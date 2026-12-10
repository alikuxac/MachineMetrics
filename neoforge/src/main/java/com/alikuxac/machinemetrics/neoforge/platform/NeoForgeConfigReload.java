package com.alikuxac.machinemetrics.neoforge.platform;

import com.alikuxac.machinemetrics.platform.config.ConfigReload;
import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.concurrent.SynchronizedConfig;
import com.electronwill.nightconfig.toml.TomlFormat;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class NeoForgeConfigReload {

    public static void install(IEventBus modEventBus, ModContainer container) {
        Map<ModConfig.Type, ModConfig> configs = new ConcurrentHashMap<>();
        modEventBus.addListener((ModConfigEvent.Loading event) -> {
            ModConfig config = event.getConfig();
            if ("machinemetrics".equals(config.getModId())) configs.put(config.getType(), config);
        });
        modEventBus.addListener((ModConfigEvent.Unloading event) -> {
            ModConfig config = event.getConfig();
            configs.remove(config.getType(), config);
        });
        ConfigReload.setHandler(new ConfigReload.Handler() {
            @Override
            public void reloadClient() {
                reload(configs.get(ModConfig.Type.CLIENT), container);
            }

            @Override
            public void reloadServer() {
                reload(configs.get(ModConfig.Type.SERVER), container);
            }
        });
    }

    private static void reload(ModConfig config, ModContainer container) {
        if (config == null || config.getLoadedConfig() == null || config.getFullPath() == null) return;
        var loaded = config.getLoadedConfig();
        CommentedConfig replacement;
        try (var reader = Files.newBufferedReader(config.getFullPath())) {
            replacement = TomlFormat.instance().createParser().parse(reader);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not reload " + config.getFullPath(), e);
        }
        ModConfigSpec spec = (ModConfigSpec) config.getSpec();
        boolean corrected = !spec.isCorrect(replacement);
        if (corrected) spec.correct(replacement);
        // Replace content atomically while the loader's config and save path stay attached.
        ((SynchronizedConfig) loaded.config()).replaceContentBy(replacement);
        spec.afterReload();
        if (corrected) loaded.save();
        else container.acceptEvent(new ModConfigEvent.Reloading(config));
    }

    private NeoForgeConfigReload() {
    }
}
