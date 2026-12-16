package settingdust.conditional_mods;

import settingdust.preloading_tricks.api.ModCandidatesManager;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;

// FML puts early services in a separate layer. Only the GUI belongs in the game layer.
final class ClientModule {
    static void collect(ModCandidatesManager manager) {
        var module = switch (manager.getClass().getSimpleName()) {
            case "LexForgeModCandidatesManager" -> LaunchContext.adapter("ForgePlatform").clientModule();
            case "NeoForgeModCandidatesManager" -> neoModule();
            default -> null;
        };
        if (module == null) return;
        try (var input = ClientModule.class.getResourceAsStream("/META-INF/conditional_mods/" + module + ".jar")) {
            if (input == null) throw new IOException("Missing client module " + module);
            var file = Files.createTempFile("conditional-mods-" + module, ".jar");
            file.toFile().deleteOnExit();
            Files.copy(input, file, StandardCopyOption.REPLACE_EXISTING);
            manager.add(file);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot load Conditional Mods client module", e);
        }
    }

    private static String neoModule() {
        try {
            Class.forName("net.neoforged.fml.loading.EarlyServiceDiscovery", false, ClientModule.class.getClassLoader());
            return LaunchContext.adapter("ModernNeoForgePlatform").clientModule();
        } catch (ClassNotFoundException ignored) {
            return LaunchContext.adapter("NeoForgePlatform").clientModule();
        }
    }
}
