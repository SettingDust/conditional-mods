package settingdust.conditional_mods;

import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforgespi.locating.IModFile;
import settingdust.preloading_tricks.api.ModManager;

import java.util.HashMap;
import java.util.Objects;

final class NeoForgeMetadata {
    static LaunchContext capture(ModManager<?> manager, boolean client, String minecraftVersion) {
        var versions = new HashMap<String, String>();
        for (var mod : manager.all()) {
            var file = (IModFile) mod;
            if (file.getModFileInfo() == null) continue;
            for (var info : file.getModInfos()) {
                versions.put(info.getModId(), info.getVersion().toString());
            }
        }
        // During discovery, newer FML may still lack a launch argument for the game version.
        versions.computeIfAbsent("minecraft", id -> Objects.requireNonNull(minecraftVersion, "Missing Minecraft version"));
        return new LaunchContext(FMLPaths.CONFIGDIR.get(), "neoforge", client ? "client" : "server", versions);
    }
}
