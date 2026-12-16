package settingdust.conditional_mods_test;

import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(NeoGameTests.MOD_ID)
public final class NeoGameTests {
    static final String MOD_ID = "conditional_mods_test";

    public NeoGameTests(IEventBus bus) {
        var functions = DeferredRegister.create(Registries.TEST_FUNCTION, MOD_ID);
        functions.register("disable_mod", () -> NeoGameTests::disableMod);
        functions.register(bus);
    }

    private static void disableMod(GameTestHelper test) {
        ModAssertions.check(ModList.get()::isLoaded);
        test.succeed();
    }
}
