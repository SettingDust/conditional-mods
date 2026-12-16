package settingdust.conditional_mods;

import net.neoforged.fml.loading.FMLLoader;
import settingdust.preloading_tricks.api.ModManager;

final class ModernNeoForgePlatform implements LaunchContext.Platform {
    @Override
    public String clientModule() {
        return FMLLoader.getCurrent().getDist().isClient() ? "neoModern" : null;
    }

    @Override
    public LaunchContext capture(ModManager<?> manager) {
        var loader = FMLLoader.getCurrent();
        return NeoForgeMetadata.capture(manager, loader.getDist().isClient(), loader.getVersionInfo().mcVersion());
    }
}
