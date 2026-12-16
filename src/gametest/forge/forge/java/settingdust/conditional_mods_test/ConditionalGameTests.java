package settingdust.conditional_mods_test;

import net.minecraftforge.fml.ModList;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder("conditional_mods_test")
@PrefixGameTestTemplate(false)
public final class ConditionalGameTests {
    @GameTest(template = "empty")
    public static void disableMod(GameTestHelper test) {
        ModAssertions.check(ModList.get()::isLoaded);
        test.succeed();
    }
}
