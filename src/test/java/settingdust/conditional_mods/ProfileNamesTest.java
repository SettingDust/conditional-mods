package settingdust.conditional_mods;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import settingdust.conditional_mods.export.ProfileNames;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProfileNamesTest {
    @Test void collectsNestedProfileConditionsOnly(@TempDir Path rules) throws IOException {
        assertEquals(List.of("default"), ProfileNames.read(rules));
        Files.writeString(Files.createDirectory(rules.resolve("pack")).resolve("visual.json"), """
                [{"conditions":{"type":"not","condition":{"type":"profile","value":"lite"}}},
                 {"conditions":[{"type":"profile","value":"lite"},{"type":"os","value":"linux"},
                    {"type":"any_of","conditions":[{"type":"profile","value":"full"}]}]}]
                """);
        assertEquals(List.of("default", "full", "lite"), ProfileNames.read(rules));
    }
}
