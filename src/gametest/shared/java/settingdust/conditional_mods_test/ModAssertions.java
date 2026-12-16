package settingdust.conditional_mods_test;

import java.util.function.Predicate;

public final class ModAssertions {
    public static void check(Predicate<String> loaded) {
        if (!loaded.test("conditional_mods_control"))
            throw new AssertionError("The control mod was not loaded");
        if (loaded.test("conditional_mods_disabled"))
            throw new AssertionError("The matching mod survived SETUP_MODS");
    }
}
