package settingdust.conditional_mods_test.fabric;

import net.fabricmc.fabric.api.gametest.v1.FabricGameTest;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.fabricmc.loader.api.FabricLoader;
import settingdust.conditional_mods_test.ModAssertions;

public final class ConditionalGameTests {
    @GameTest(template = FabricGameTest.EMPTY_STRUCTURE)
    public void disableMod(GameTestHelper helper) {
        ModAssertions.check(FabricLoader.getInstance()::isModLoaded);
        helper.succeed();
    }
}
