package settingdust.conditional_mods.api;

import settingdust.preloading_tricks.util.Event;

public final class ConditionalModsCallbacks {
    private ConditionalModsCallbacks() {}

    /** Subscribe from a PreloadingEntrypoint before SETUP_MODS. */
    public static final Event<RegisterConditions> REGISTER_CONDITIONS = new Event<>(listeners ->
            registry -> listeners.forEach(listener -> listener.register(registry)));

    @FunctionalInterface
    public interface RegisterConditions {
        void register(ConditionRegistry registry);
    }
}
