package settingdust.conditional_mods.client;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.FMLPaths;
import settingdust.conditional_mods.export.SideRuleExporter.Side;

import java.util.HashMap;
import java.util.Map;

@Mod("conditional_mods")
public final class ConditionalModsForge {
    public ConditionalModsForge() {
        if (!ModList.get().isLoaded("fzzy_config")) return;
        ClientConfig.register(FMLPaths.GAMEDIR.get(), "forge", ConditionalModsForge::modSides);
    }

    private static Map<String, Side> modSides() {
        var sides = new HashMap<String, Side>();
        for (var file : ModList.get().getModFiles()) {
            if (file.getConfig().<Boolean>getConfigElement("clientSideOnly").orElse(false)) {
                file.getMods().forEach(mod -> sides.put(mod.getModId(), Side.CLIENT));
            }
        }
        return sides;
    }
}
