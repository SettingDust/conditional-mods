package settingdust.conditional_mods.client;

import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModList;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.fml.javafmlmod.AutomaticEventSubscriber;
import settingdust.conditional_mods.export.SideRuleExporter.Side;

import java.lang.annotation.ElementType;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;

@Mod("conditional_mods")
public final class ConditionalModsNeoForge {
    public ConditionalModsNeoForge() {
        if (!ModList.get().isLoaded("fzzy_config")) return;
        ClientConfig.register(FMLPaths.GAMEDIR.get(), "neoforge", ConditionalModsNeoForge::modSides);
    }

    private static Map<String, Side> modSides() {
        var sides = new HashMap<String, Side>();
        for (var file : ModList.get().getModFiles()) {
            var ids = new HashSet<String>();
            file.getMods().forEach(mod -> ids.add(mod.getModId()));
            var found = new HashSet<String>();
            var declared = new HashSet<Side>();
            var scan = file.getFile().getScanResult();
            if (scan == null) continue;
            for (var entry : scan.getAnnotatedBy(Mod.class, ElementType.TYPE).toList()) {
                var data = entry.annotationData();
                var dist = AutomaticEventSubscriber.getSides(data.get("dist"));
                if (dist.size() != 1) {
                    declared.clear();
                    break;
                }
                found.add((String) data.get("value"));
                declared.add(dist.iterator().next().isClient() ? Side.CLIENT : Side.SERVER);
            }
            // A shared entrypoint or a second mod on the other side vetoes the whole file.
            if (ids.equals(found) && declared.size() == 1) {
                var side = declared.iterator().next();
                ids.forEach(id -> sides.put(id, side));
            }
        }
        return sides;
    }
}
