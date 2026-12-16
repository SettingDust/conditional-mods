package settingdust.conditional_mods;

import settingdust.preloading_tricks.api.PreloadingEntrypoint;
import settingdust.preloading_tricks.api.PreloadingTricksCallbacks;

public final class ConditionalMods implements PreloadingEntrypoint {
    public ConditionalMods() {
        PreloadingTricksCallbacks.SETUP_MODS.register(manager ->
                System.getLogger("conditional_mods").log(System.Logger.Level.DEBUG,
                        "Discovered {0} mods before initialization", manager.all().size()));
    }
}
