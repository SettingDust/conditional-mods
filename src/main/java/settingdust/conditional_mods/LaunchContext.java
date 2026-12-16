package settingdust.conditional_mods;

import settingdust.preloading_tricks.api.ModManager;

import java.nio.file.Path;
import java.util.Map;

record LaunchContext(Path configDirectory, String loader, String environment, Map<String, String> mods) {
    interface Platform {
        LaunchContext capture(ModManager<?> manager);

        default String clientModule() { return null; }

        default String openGlVersion() {
            return OpenGlVersion.detect();
        }
    }

    // Resolve only the active adapter. The others may require a newer JVM or absent loader APIs.
    static Platform platform(String managerClass) {
        var adapter = switch (managerClass) {
            case "settingdust.preloading_tricks.fabric.FabricModManager" -> "FabricPlatform";
            case "settingdust.preloading_tricks.forge.modlauncher.LexForgeModManager" -> "ForgePlatform";
            case "settingdust.preloading_tricks.neoforge.modlauncher.NeoForgeModManager" -> "NeoForgePlatform";
            case "settingdust.preloading_tricks.neoforge.fancy_mod_loader.NeoForgeModManager" -> "ModernNeoForgePlatform";
            default -> throw new IllegalArgumentException("Unsupported Preloading Tricks manager: " + managerClass);
        };
        return adapter(adapter);
    }

    static Platform adapter(String adapter) {
        try {
            return Class.forName(LaunchContext.class.getPackageName() + "." + adapter)
                    .asSubclass(Platform.class).getDeclaredConstructor().newInstance();
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("Cannot load " + adapter, e);
        }
    }
}
