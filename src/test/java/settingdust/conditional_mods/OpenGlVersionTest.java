package settingdust.conditional_mods;

import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;
import settingdust.conditional_mods.api.ConditionContext;

import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

import static org.junit.jupiter.api.Assertions.*;

class OpenGlVersionTest {
    private final ConditionContext client = new ConditionContext("client", "fabric", "default", false, Map.of());
    private final ConditionContext server = new ConditionContext("server", "forge", "default", false, Map.of());

    private Predicate<ConditionContext> condition(Conditions registry, String version) {
        return registry.parse(JsonParser.parseString("""
                {"type":"opengl_version","version":"%s"}
                """.formatted(version)));
    }

    @Test void checksOnceOnClientAndNeverOnServer() {
        var calls = new AtomicInteger();
        var registry = new Conditions(new OpenGlVersion(() -> {
            calls.incrementAndGet();
            return "4.3.0 NVIDIA";
        }));
        var supported = condition(registry, ">=4.3 <4.6");
        assertFalse(supported.test(server));
        assertEquals(0, calls.get());
        assertTrue(supported.test(client));
        assertFalse(condition(registry, "<4.3").test(client));
        assertTrue(condition(registry, "4.x").test(client));
        assertEquals(1, calls.get());
    }

    @Test void ignoresUnknownWindowVersions() {
        for (String version : new String[]{null, "", "unknown", "0.0"}) {
            var registry = new Conditions(new OpenGlVersion(() -> version));
            assertFalse(condition(registry, "<4.6").test(client));
            assertFalse(condition(registry, "*").test(client));
        }
    }

    @Test void missingNativeLibraryDoesNotMatchEvenLowVersions() {
        var calls = new AtomicInteger();
        var registry = new Conditions(new OpenGlVersion(() -> {
            calls.incrementAndGet();
            throw new UnsatisfiedLinkError("GLFW unavailable");
        }));
        assertFalse(condition(registry, "<4.3").test(client));
        assertFalse(condition(registry, "*").test(client));
        assertEquals(1, calls.get());
    }
}
