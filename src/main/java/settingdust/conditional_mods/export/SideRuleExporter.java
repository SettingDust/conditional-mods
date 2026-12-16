package settingdust.conditional_mods.export;

import com.google.gson.GsonBuilder;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.LinkOption;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

import static java.nio.charset.StandardCharsets.UTF_8;

public final class SideRuleExporter {
    public static final Set<String> PROTECTED = Set.of("minecraft", "java", "fabricloader",
            "forge", "neoforge", "conditional_mods", "preloading_tricks", "fzzy_config");

    private SideRuleExporter() {}

    public enum Side { CLIENT, SERVER }

    public static String export(Path gameDir, String loader, Map<String, Side> mods) throws IOException {
        var clients = new ArrayList<String>();
        var servers = new ArrayList<String>();
        new TreeMap<>(mods).forEach((id, side) -> {
            if (PROTECTED.contains(id)) return;
            if (side == Side.CLIENT) clients.add(id);
            if (side == Side.SERVER) servers.add(id);
        });
        var rules = Files.createDirectories(gameDir.resolve("config/conditional_mods/rules"));
        write(rules.resolve("side-rules.generated.json"), List.of(
                rule(loader, "server", clients), rule(loader, "client", servers)));
        return "Client-only: " + clients.size() + ", server-only: " + servers.size();
    }

    private record Condition(String type, String value) {}
    private record Rule(List<Condition> conditions, List<String> disable, String generatedBy) {}

    private static Rule rule(String loader, String environment, List<String> ids) {
        return new Rule(List.of(new Condition("loader", loader), new Condition("environment", environment)), ids,
                "conditional_mods:CHECKSUM");
    }

    private static String checksum(String text) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(text.getBytes(UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new AssertionError(e);
        }
    }

    private static void write(Path target, List<Rule> rules) throws IOException {
        var json = new GsonBuilder().setPrettyPrinting().create().toJson(rules) + "\n";
        var output = json.replace("conditional_mods:CHECKSUM", "conditional_mods:" + checksum(json));
        var temp = Files.createTempFile(target.getParent(), "side-rules", ".tmp");
        try {
            Files.writeString(temp, output);
            if (Files.notExists(target, LinkOption.NOFOLLOW_LINKS)) {
                Files.move(temp, target);
                return;
            }
            if (!Files.isRegularFile(target, LinkOption.NOFOLLOW_LINKS)) throw new IOException("Unsafe file: " + target);
            var old = Files.readString(target);
            if (old.equals(output)) return;
            // Refuse to replace either a hand-written file or a modified export.
            var unsigned = old.replaceAll("conditional_mods:[a-f0-9]{64}", "conditional_mods:CHECKSUM");
            if (old.equals(unsigned) || !old.equals(unsigned.replace("conditional_mods:CHECKSUM",
                    "conditional_mods:" + checksum(unsigned))))
                throw new IOException("Refusing to overwrite edited rules: " + target);
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }
}
