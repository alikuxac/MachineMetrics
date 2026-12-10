package com.alikuxac.machinemetrics.forge.platform;

import com.alikuxac.machinemetrics.platform.config.ConfigReload;
import com.electronwill.nightconfig.core.CommentedConfig;
import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import com.electronwill.nightconfig.toml.TomlFormat;
import net.minecraftforge.fml.ModContainer;
import net.minecraftforge.fml.config.ConfigTracker;
import net.minecraftforge.fml.config.IConfigEvent;
import net.minecraftforge.fml.config.ModConfig;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;

public final class ForgeConfigReload {

    public static void install(ModContainer container) {
        ConfigReload.setHandler(new ConfigReload.Handler() {
            @Override
            public void reloadClient() {
                reload(ModConfig.Type.CLIENT, container);
            }

            @Override
            public void reloadServer() {
                reload(ModConfig.Type.SERVER, container);
            }
        });
    }

    private static void reload(ModConfig.Type type, ModContainer container) {
        for (ModConfig config : ConfigTracker.INSTANCE.configSets().get(type)) {
            if (!"machinemetrics".equals(config.getModId())
                    || !(config.getConfigData() instanceof CommentedFileConfig data)) continue;
            CommentedConfig replacement;
            try (var reader = Files.newBufferedReader(data.getNioPath())) {
                replacement = TomlFormat.instance().createParser().parse(reader);
            } catch (IOException e) {
                throw new UncheckedIOException("Could not reload " + data.getNioPath(), e);
            }
            if (!config.getSpec().isCorrect(replacement)) config.getSpec().correct(replacement);
            data.bulkCommentedUpdate(current -> {
                current.clear();
                current.clearComments();
                current.putAll(replacement);
                current.putAllComments(replacement);
            });
            config.getSpec().afterReload();
            container.dispatchConfigEvent(IConfigEvent.reloading(config));
        }
    }

    private ForgeConfigReload() {
    }
}
