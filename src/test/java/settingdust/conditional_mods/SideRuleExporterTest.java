package settingdust.conditional_mods;

import settingdust.conditional_mods.export.SideRuleExporter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Set;
import java.util.Map;

import static settingdust.conditional_mods.export.SideRuleExporter.Side.*;
import static org.junit.jupiter.api.Assertions.*;

class SideRuleExporterTest {
    @TempDir Path game;

    private Path output() {
        return game.resolve("config/conditional_mods/rules/side-rules.generated.json");
    }

    private Set<String> disabled(String loader, String side, String... ids) throws IOException {
        var available = new HashMap<String, String>();
        for (var id : ids) available.put(id, "1");
        var result = new HashSet<String>();
        Rules.apply(game.resolve("config/conditional_mods"), loader, side, available, result::addAll);
        return result;
    }

    @Test void exportsOnlyReportedModsForTheSelectedLoaderAndOppositeSide() throws IOException {
        var summary = SideRuleExporter.export(game, "fabric", Map.of("graphics", CLIENT, "admin", SERVER));
        assertEquals("Client-only: 1, server-only: 1", summary);
        assertEquals(Set.of("graphics"), disabled("fabric", "server", "graphics", "admin", "other"));
        assertEquals(Set.of("admin"), disabled("fabric", "client", "graphics", "admin", "other"));
        assertTrue(disabled("forge", "server", "graphics", "admin").isEmpty());
    }

    @Test void ignoresProtectedIds() throws IOException {
        var mods = new HashMap<String, SideRuleExporter.Side>();
        Rules.PROTECTED.forEach(id -> mods.put(id, CLIENT));
        assertEquals("Client-only: 0, server-only: 0", SideRuleExporter.export(game, "forge", mods));
    }

    @Test void refreshesOnlyUnmodifiedExports() throws IOException {
        var mods = Map.of("visual", CLIENT);
        var manual = Files.createDirectories(output().getParent()).resolve("manual.json");
        Files.writeString(manual, "[]");
        SideRuleExporter.export(game, "fabric", mods);
        var original = Files.readString(output());
        SideRuleExporter.export(game, "fabric", mods);
        assertEquals(original, Files.readString(output()));
        SideRuleExporter.export(game, "fabric", Map.of());
        assertTrue(disabled("fabric", "server", "visual").isEmpty());
        assertEquals("[]", Files.readString(manual));
        for (var edited : Set.of("[]", original.replace("visual", "edited"))) {
            Files.writeString(output(), edited);
            assertThrows(IOException.class, () -> SideRuleExporter.export(game, "fabric", mods));
            assertEquals(edited, Files.readString(output()));
        }
    }
}
