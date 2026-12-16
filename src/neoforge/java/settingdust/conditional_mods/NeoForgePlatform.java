package settingdust.conditional_mods;

import net.neoforged.fml.loading.FMLLoader;
import settingdust.preloading_tricks.api.ModManager;

final class NeoForgePlatform implements LaunchContext.Platform {
    @Override
    public LaunchContext capture(ModManager<?> manager) {
        return NeoForgeMetadata.capture(manager, FMLLoader.getDist().isClient(), FMLLoader.versionInfo().mcVersion());
    }
}
