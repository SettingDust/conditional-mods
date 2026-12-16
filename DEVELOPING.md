# Developing Conditional Mods

## Build and test

Run `./gradlew build` to build the universal JAR and run unit and distribution checks. Run `./gradlew gameTest` to test the packaged mod on dedicated servers. On Windows, use `gradlew.bat`.

Use the unclassified JAR in `build/libs/` for distribution. The platform and bundle JARs are intermediate artifacts.

| Loader | Compilation baseline | Java |
| --- | --- | --- |
| Fabric | Minecraft 1.20.1, same adapter for newer releases | 17 or the game minimum |
| Forge | Minecraft 1.20.1 | 17 |
| NeoForge (ModLauncher) | Minecraft 1.21.1 | 21 |
| NeoForge (FancyModLoader) | Minecraft 26.1.2 | 25 |

The actual game versions depend on Preloading Tricks and the loader APIs. These baselines describe compilation, not a list of game launches tested. Forge loads this jar as a service library. Install Preloading Tricks explicitly even if the loader does not report a missing dependency.

## Custom types

Subscribe from a Preloading Tricks `PreloadingEntrypoint` before `SETUP_MODS`. Use a unique namespaced type. The registry can also parse nested conditions.

```java
ConditionalModsCallbacks.REGISTER_CONDITIONS.register(registry ->
    registry.register("example:client_first", (json, types) ->
        context -> context.firstLaunch() && context.environment().equals("client")));
```
