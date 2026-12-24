package net.neoforged.fml.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.config.ModConfigEvent;

import java.nio.file.Path;

public final class LoadedConfigFixture {
    public static ModConfig create(ModConfig.Type type, IConfigSpec spec, ModContainer container,
                                   Path path, CommentedConfig data) {
        ModConfig config = ConfigTracker.INSTANCE.registerConfig(type, spec, container, path.getFileName().toString());
        config.setConfig(new LoadedConfig(data, path, config), ModConfigEvent.Loading::new);
        return config;
    }
}
