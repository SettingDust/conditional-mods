package settingdust.conditional_mods;

import settingdust.preloading_tricks.api.PreloadingEntrypoint;
import settingdust.preloading_tricks.api.PreloadingTricksCallbacks;

import java.io.IOException;
import java.io.UncheckedIOException;

public final class ConditionalMods implements PreloadingEntrypoint {
    public ConditionalMods() {
        PreloadingTricksCallbacks.SETUP_MODS.register(manager -> {
            var launch = LaunchContext.platform(manager.getClass().getName()).capture(manager);
            try {
                Rules.apply(launch.configDirectory().resolve("conditional_mods"), launch.loader(),
                        launch.environment(), launch.mods(), ids -> {
                            if (!manager.removeByIds(ids)) throw new IllegalStateException("Failed to disable " + ids);
                            System.getLogger("conditional_mods").log(System.Logger.Level.INFO, "Disabled {0}", ids);
                        });
            } catch (IOException e) {
                throw new UncheckedIOException("Cannot process Conditional Mods configuration", e);
            }
        });
    }
}
