package settingdust.conditional_mods.client;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import settingdust.conditional_mods.export.SideRuleExporter.Side;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;

public final class ConditionalModsFabric implements ClientModInitializer {
    @Override public void onInitializeClient() {
        var loader = FabricLoader.getInstance();
        if (!loader.isModLoaded("fzzy_config")) return;
        var version = loader.getModContainer("minecraft").orElseThrow().getMetadata().getVersion().getFriendlyString();
        Supplier<Map<String, Side>> metadata = ConditionalModsFabric::modSides;
        if (version.startsWith("1.")) ClientConfig.register(loader.getGameDir(), "fabric", metadata);
        else {
            try {
                Class.forName("settingdust.conditional_mods.modern.ClientConfig")
                        .getMethod("register", java.nio.file.Path.class, String.class, Supplier.class)
                        .invoke(null, loader.getGameDir(), "fabric", metadata);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Cannot register Conditional Mods config", e);
            }
        }
    }

    private static Map<String, Side> modSides() {
        var sides = new HashMap<String, Side>();
        for (var mod : FabricLoader.getInstance().getAllMods()) {
            var metadata = mod.getMetadata();
            switch (metadata.getEnvironment()) {
                case CLIENT -> sides.put(metadata.getId(), Side.CLIENT);
                case SERVER -> sides.put(metadata.getId(), Side.SERVER);
            }
        }
        return sides;
    }
}
