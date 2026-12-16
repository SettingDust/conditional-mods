package settingdust.conditional_mods;

import com.google.gson.JsonElement;
import settingdust.conditional_mods.export.SideRuleExporter;
import com.google.gson.JsonParser;
import settingdust.conditional_mods.api.ConditionContext;
import settingdust.conditional_mods.api.ConditionalModsCallbacks;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

final class Rules {
    static final Set<String> PROTECTED = SideRuleExporter.PROTECTED;

    static void apply(Path root, String loader, String environment, Map<String, String> mods,
                      Consumer<Set<String>> disable)
            throws IOException {
        apply(root, loader, environment, mods, new OpenGlVersion(OpenGlVersion::detect), disable);
    }

    static void apply(Path root, String loader, String environment, Map<String, String> mods,
                      OpenGlVersion openGl, Consumer<Set<String>> disable) throws IOException {
        var rules = Files.createDirectories(root.resolve("rules"));
        var config = root.resolve("config.json");
        if (Files.notExists(config))
            Files.writeString(config, """
                    {
                      "profile": "default",
                      "developmentMode": true
                    }
                    """, StandardOpenOption.CREATE_NEW);
        var marker = root.resolve(".initialized");
        var context = new ConditionContext(environment, loader, profile(config), Files.notExists(marker), mods);
        var conditions = new Conditions(openGl);
        ConditionalModsCallbacks.REGISTER_CONDITIONS.getInvoker().register(conditions);
        var disabled = new LinkedHashSet<String>();
        try (var paths = Files.walk(rules)) {
            for (var path : paths.filter(p -> p.toString().endsWith(".json") && Files.isRegularFile(p)).sorted().toList()) {
                try (var reader = Files.newBufferedReader(path)) {
                    for (var rule : elements(JsonParser.parseReader(reader))) {
                        var object = rule.getAsJsonObject();
                        var test = conditions.parse(object.get("conditions"));
                        var targets = elements(object.get("disable")).stream()
                                .map(id -> Conditions.string(id, "disable")).toList();
                        if (!test.test(context)) continue;
                        for (var id : targets) {
                            if (PROTECTED.contains(id)) throw new IllegalArgumentException("Cannot disable " + id);
                            if (mods.containsKey(id)) disabled.add(id);
                        }
                    }
                } catch (RuntimeException e) {
                    throw new IllegalArgumentException("Invalid rule in " + path + ": " + e.getMessage(), e);
                }
            }
        }
        if (!disabled.isEmpty()) disable.accept(disabled);
        if (context.firstLaunch()) Files.createFile(marker);
    }

    private static String profile(Path config) throws IOException {
        try (var reader = Files.newBufferedReader(config)) {
            return Conditions.string(JsonParser.parseReader(reader).getAsJsonObject().get("profile"), "profile");
        } catch (RuntimeException e) {
            throw new IllegalArgumentException("Invalid profile in " + config, e);
        }
    }

    private static List<JsonElement> elements(JsonElement json) {
        if (json == null) throw new IllegalArgumentException("Missing disable");
        return json.isJsonArray() ? json.getAsJsonArray().asList() : List.of(json);
    }
}
