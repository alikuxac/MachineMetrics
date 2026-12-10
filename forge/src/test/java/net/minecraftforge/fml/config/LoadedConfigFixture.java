package net.minecraftforge.fml.config;

import com.electronwill.nightconfig.core.CommentedConfig;
import net.minecraftforge.fml.ModContainer;

public final class LoadedConfigFixture {
    public static ModConfig create(ModConfig.Type type, IConfigSpec<?> spec, ModContainer container,
                                   String fileName, CommentedConfig data) {
        ModConfig config = new ModConfig(type, spec, container, fileName);
        config.setConfigData(data);
        return config;
    }
}
