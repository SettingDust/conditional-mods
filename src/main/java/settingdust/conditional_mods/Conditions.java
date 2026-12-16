package settingdust.conditional_mods;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import settingdust.conditional_mods.api.ConditionContext;
import settingdust.conditional_mods.api.ConditionRegistry;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.function.Predicate;

final class Conditions implements ConditionRegistry {
    private final Map<String, Factory> factories = new HashMap<>();

    Conditions(OpenGlVersion openGl) {
        register("profile", (json, registry) -> {
            var value = string(json.get("value"), "value");
            return ctx -> value.equals(ctx.profile());
        });
        register("environment", (json, registry) -> {
            var value = string(json.get("value"), "value");
            if (!value.equals("client") && !value.equals("server"))
                throw new IllegalArgumentException("Expected client or server");
            return ctx -> value.equals(ctx.environment());
        });
        register("os", (json, registry) -> {
            var value = string(json.get("value"), "value");
            if (!List.of("windows", "macos", "linux", "other").contains(value))
                throw new IllegalArgumentException("Expected windows, macos, linux or other");
            var current = operatingSystem(System.getProperty("os.name", ""));
            return ctx -> value.equals(current);
        });
        register("loader", (json, registry) -> {
            var value = string(json.get("value"), "value");
            return ctx -> value.equals(ctx.loader());
        });
        register("first_launch", (json, registry) -> {
            var value = json.get("value");
            if (value != null && !(value.isJsonPrimitive() && value.getAsJsonPrimitive().isBoolean()))
                throw new IllegalArgumentException("first_launch value must be boolean");
            boolean expected = value == null || value.getAsBoolean();
            return ctx -> ctx.firstLaunch() == expected;
        });
        register("mod_loaded", (json, registry) -> {
            var id = string(json.get("mod"), "mod");
            return json.has("version") ? version(id, json) : ctx -> ctx.mods().containsKey(id);
        });
        register("minecraft_version", (json, registry) -> version("minecraft", json));
        register("opengl_version", (json, registry) -> {
            var predicate = VersionPredicate.parse(string(json.get("version"), "version"));
            return ctx -> ctx.environment().equals("client") && openGl.matches(predicate);
        });
        register("system_property", (json, registry) -> {
            var key = string(json.get("key"), "key");
            var value = string(json.get("value"), "value");
            return ctx -> value.equals(System.getProperty(key));
        });
        register("not", (json, registry) -> registry.parse(json.get("condition")).negate());
        register("all_of", (json, registry) -> all(json.get("conditions")));
        register("any_of", (json, registry) -> {
            var children = children(json.get("conditions"));
            return ctx -> children.stream().anyMatch(child -> child.test(ctx));
        });
    }

    static String operatingSystem(String name) {
        var normalized = name.toLowerCase(Locale.ROOT);
        if (normalized.startsWith("windows")) return "windows";
        if (normalized.startsWith("mac") || normalized.startsWith("darwin")) return "macos";
        if (normalized.startsWith("linux")) return "linux";
        return "other";
    }

    private static Predicate<ConditionContext> version(String id, JsonObject json) {
        try {
            var predicate = VersionPredicate.parse(string(json.get("version"), "version"));
            return ctx -> {
                var installed = ctx.mods().get(id);
                return installed != null && predicate.test(installed);
            };
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("Invalid version predicate for " + id, e);
        }
    }

    static String string(JsonElement json, String field) {
        if (json == null || !json.isJsonPrimitive() || !json.getAsJsonPrimitive().isString()
                || json.getAsString().isBlank())
            throw new IllegalArgumentException("Expected a non-blank string for " + field);
        return json.getAsString();
    }

    private List<Predicate<ConditionContext>> children(JsonElement json) {
        if (json == null || !json.isJsonArray()) throw new IllegalArgumentException("Expected conditions array");
        var children = new ArrayList<Predicate<ConditionContext>>();
        for (var child : json.getAsJsonArray()) children.add(parse(child));
        return children;
    }

    private Predicate<ConditionContext> all(JsonElement json) {
        var children = children(json);
        return ctx -> children.stream().allMatch(child -> child.test(ctx));
    }

    @Override
    public void register(String type, Factory factory) {
        if (type.isBlank() || factories.putIfAbsent(type, Objects.requireNonNull(factory)) != null)
            throw new IllegalArgumentException("Invalid or duplicate condition type: " + type);
    }

    @Override
    public Predicate<ConditionContext> parse(JsonElement json) {
        if (json != null && json.isJsonArray()) return all(json);
        if (json == null || !json.isJsonObject()) throw new IllegalArgumentException("Expected condition object or array");
        var object = json.getAsJsonObject();
        var type = string(object.get("type"), "type");
        var factory = factories.get(type);
        if (factory == null) throw new IllegalArgumentException("Unknown condition type: " + type);
        return factory.parse(object, this);
    }
}
