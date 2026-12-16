package settingdust.conditional_mods.export;

import com.google.gson.JsonElement;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

public final class ProfileNames {
    private ProfileNames() {}

    public static List<String> read(Path rules) {
        var names = new TreeSet<String>();
        names.add("default");
        if (!Files.isDirectory(rules)) return List.copyOf(names);
        try (var files = Files.walk(rules)) {
            for (var file : files.filter(Files::isRegularFile).filter(p -> p.toString().endsWith(".json")).toList()) {
                try (var reader = Files.newBufferedReader(file)) {
                    collect(JsonParser.parseReader(reader), names);
                } catch (IOException | RuntimeException e) {
                    System.getLogger("conditional_mods").log(System.Logger.Level.WARNING, "Cannot read " + file, e);
                }
            }
        } catch (IOException e) {
            System.getLogger("conditional_mods").log(System.Logger.Level.WARNING, "Cannot list " + rules, e);
        }
        return List.copyOf(names);
    }

    private static void collect(JsonElement node, Set<String> names) {
        if (node == null) return;
        if (node.isJsonArray()) node.getAsJsonArray().forEach(child -> collect(child, names));
        if (!node.isJsonObject()) return;
        var object = node.getAsJsonObject();
        var value = object.get("value");
        if (object.has("type") && "profile".equals(object.get("type").getAsString())
                && value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isString()
                && !value.getAsString().isBlank()) names.add(value.getAsString());
        collect(object.get("conditions"), names);
        collect(object.get("condition"), names);
    }
}
