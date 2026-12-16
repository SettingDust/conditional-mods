package settingdust.conditional_mods;

import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.forgespi.locating.IModFile;
import settingdust.preloading_tricks.api.ModManager;

import java.util.HashMap;

final class ForgePlatform implements LaunchContext.Platform {
    @Override
    public String clientModule() {
        return FMLLoader.getDist().isClient() ? "forge" : null;
    }

    @Override
    public String openGlVersion() {
        return net.minecraftforge.fml.loading.ImmediateWindowHandler.getGLVersion();
    }

    @Override
    public LaunchContext capture(ModManager<?> manager) {
        var versions = new HashMap<String, String>();
        for (var mod : manager.all()) {
            var file = (IModFile) mod;
            if (file.getModFileInfo() == null) continue;
            for (var info : file.getModInfos()) {
                versions.put(info.getModId(), info.getVersion().toString());
            }
        }
        versions.putIfAbsent("minecraft", FMLLoader.versionInfo().mcVersion());
        return new LaunchContext(FMLPaths.CONFIGDIR.get(), "forge",
                FMLLoader.getDist().isClient() ? "client" : "server", versions);
    }
}
