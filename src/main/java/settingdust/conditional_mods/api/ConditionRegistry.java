package settingdust.conditional_mods.api;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

import java.util.function.Predicate;

public interface ConditionRegistry {
    void register(String type, Factory factory);

    /** Parse a nested condition or an array (logical AND). */
    Predicate<ConditionContext> parse(JsonElement json);

    @FunctionalInterface
    interface Factory {
        Predicate<ConditionContext> parse(JsonObject json, ConditionRegistry registry);
    }
}
