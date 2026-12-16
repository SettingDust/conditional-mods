package settingdust.conditional_mods;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import settingdust.conditional_mods.api.ConditionalModsCallbacks;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class RulesTest {
    @TempDir Path root;

    private Set<String> launch() throws IOException {
        var result = new HashSet<String>();
        Rules.apply(root, "fabric", "client", Map.of("a", "1.2.0", "b", "2", "c", "3"), result::addAll);
        return result;
    }

    private void rule(String name, String json) throws IOException {
        var file = root.resolve("rules").resolve(name);
        Files.createDirectories(file.getParent());
        Files.writeString(file, json);
    }

    @Test void normalizesOperatingSystemNames() {
        assertEquals("windows", Conditions.operatingSystem("Windows 11"));
        assertEquals("macos", Conditions.operatingSystem("Mac OS X"));
        assertEquals("macos", Conditions.operatingSystem("Darwin"));
        assertEquals("linux", Conditions.operatingSystem("LINUX"));
        assertEquals("other", Conditions.operatingSystem("FreeBSD"));
    }

    @Test void osMatchesOnlyTheCurrentPlatform() throws IOException {
        var current = Conditions.operatingSystem(System.getProperty("os.name"));
        for (var os : Set.of("windows", "macos", "linux", "other")) {
            rule("os.json", """
                    {"conditions":{"type":"os","value":"%s"},"disable":"a"}
                    """.formatted(os));
            assertEquals(os.equals(current) ? Set.of("a") : Set.of(), launch());
        }
        rule("os.json", """
                {"conditions":{"type":"os","value":"windwos"},"disable":"a"}
                """);
        assertThrows(IllegalArgumentException.class, this::launch);
    }

    @Test void loaderAndGameVersionUseThePlatformSnapshot() throws IOException {
        rule("platform.json", """
                {"conditions":[{"type":"loader","value":"neoforge"},
                               {"type":"minecraft_version","version":">=1.21"}],"disable":"a"}
                """);
        for (var loader : Set.of("fabric", "forge", "neoforge")) {
            var removed = new HashSet<String>();
            Rules.apply(root, loader, "server", Map.of("minecraft", "1.21.1", "a", "1"), removed::addAll);
            assertEquals(loader.equals("neoforge") ? Set.of("a") : Set.of(), removed);
        }
    }

    @Test void protectsLoaderIds() throws IOException {
        for (var id : Set.of("forge", "neoforge", "fabricloader")) {
            rule("loader.json", """
                    {"conditions":[],"disable":"%s"}
                    """.formatted(id));
            assertThrows(IllegalArgumentException.class, this::launch);
        }
    }

    @Test void firstLaunchIsIndependentOfBundledProfile() throws IOException {
        Files.writeString(root.resolve("config.json"), """
                {"profile":"lite"}
                """);
        rule("nested/test.json", """
                [
                  {"conditions":[{"type":"profile","value":"lite"},{"type":"first_launch"}],"disable":["a","b"]},
                  {"conditions":{"type":"first_launch","value":false},"disable":"c"}
                ]
                """);
        assertEquals(Set.of("a", "b"), launch());
        assertEquals(Set.of("c"), launch());
    }

    @Test void failureDoesNotConsumeFirstLaunchOrApplyPartialResults() throws IOException {
        rule("a.json", """
                {"conditions":{"type":"first_launch"},"disable":"a"}
                """);
        rule("b.json", """
                {"conditions":{"type":"unknown"},"disable":"b"}
                """);
        var error = assertThrows(IllegalArgumentException.class, () ->
                Rules.apply(root, "fabric", "client", Map.of("a", "1"), ids -> fail("Partial result")));
        assertTrue(error.getMessage().contains("b.json"));
        Files.delete(root.resolve("rules/b.json"));
        assertEquals(Set.of("a"), launch());
    }

    @Test void snapshotAndCustomConditions() throws IOException {
        ConditionalModsCallbacks.REGISTER_CONDITIONS.register(registry ->
                registry.register("test:wrapped", (json, types) -> types.parse(json.get("inner"))));
        rule("a.json", """
                {"conditions":{"type":"profile","value":"default"},"disable":"a"}
                """);
        rule("b.json", """
                {"conditions":[
                  {"type":"test:wrapped","inner":{"type":"mod_loaded","mod":"a","version":">=1.1"}},
                  {"type":"any_of","conditions":[{"type":"environment","value":"client"}]},
                  {"type":"not","condition":{"type":"mod_loaded","mod":"missing"}}
                ],"disable":["b","missing","b"]}
                """);
        assertEquals(Set.of("a", "b"), launch());
    }

    @Test void emptyInstallationCreatesDefaults() throws IOException {
        assertTrue(launch().isEmpty());
        assertTrue(Files.isDirectory(root.resolve("rules")));
        rule("later.json", """
                {"conditions":{"type":"first_launch"},"disable":"a"}
                """);
        assertTrue(launch().isEmpty());
    }
}
