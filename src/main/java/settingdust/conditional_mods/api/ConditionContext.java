package settingdust.conditional_mods.api;

import java.util.Map;

/** Snapshot before applying rules, including provided mod IDs. */
public record ConditionContext(String environment, String loader, String profile, boolean firstLaunch,
                               Map<String, String> mods) {
    public ConditionContext {
        mods = Map.copyOf(mods);
    }
}
