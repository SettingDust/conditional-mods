package settingdust.conditional_mods;

import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import settingdust.preloading_tricks.api.ModManager;

import java.util.HashMap;
import java.util.Locale;

final class FabricPlatform implements LaunchContext.Platform {
    @Override
    public LaunchContext capture(ModManager<?> manager) {
        var loader = FabricLoader.getInstance();
        var versions = new HashMap<String, String>();
        for (var mod : manager.all()) {
            var metadata = ((ModContainer) mod).getMetadata();
            var version = metadata.getVersion().getFriendlyString();
            versions.put(metadata.getId(), version);
            metadata.getProvides().forEach(id -> versions.putIfAbsent(id, version));
        }
        return new LaunchContext(loader.getConfigDir(), "fabric",
                loader.getEnvironmentType().name().toLowerCase(Locale.ROOT), versions);
    }
}
