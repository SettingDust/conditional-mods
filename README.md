# Conditional Mods

[CurseForge](https://www.curseforge.com/projects/1878784) · [Modrinth](https://modrinth.com/mod/conditional-mods) · [Apache License 2.0](LICENSE)

Conditional Mods disables mods at startup through Preloading Tricks 3.8.1 or later. It never edits mod jars. Install both mods and use the unclassified Conditional Mods jar. The platform and bundle jars are build intermediates.

| Loader | Compilation baseline | Java |
| --- | --- | --- |
| Fabric | Minecraft 1.20.1, same adapter for newer releases | 17 or the game minimum |
| Forge | Minecraft 1.20.1 | 17 |
| NeoForge (ModLauncher) | Minecraft 1.21.1 | 21 |
| NeoForge (FancyModLoader) | Minecraft 26.1.2 | 25 |

The actual game versions depend on Preloading Tricks and the loader APIs. These baselines describe compilation, not a list of game launches tested. Forge loads this jar as a service library. Install Preloading Tricks explicitly even if the loader does not report a missing dependency.

Set the active profile in `config/conditional_mods/config.json`. The default is `{"profile":"default"}`. Place JSON files anywhere under `config/conditional_mods/rules/`. Each file contains one rule or an array of rules.

```json
[
  {
    "conditions": [
      {"type":"profile","value":"lite"},
      {"type":"environment","value":"client"}
    ],
    "disable": ["fancy_effects", "extra_clouds"]
  },
  {
    "conditions": {"type":"first_launch"},
    "disable": "example_mod"
  }
]
```

All conditions in an array must match. An empty array matches unconditionally. All rules see the same initial mod list. Matching targets are combined and removed once. Missing targets are ignored. Invalid rules abort processing before removal.

## Conditions

| Type | Fields |
| --- | --- |
| `first_launch` | Optional boolean `value`, default `true`. Set `false` for subsequent launches. |
| `profile` | Exact profile name in `value`. |
| `loader` | `value` is `fabric`, `forge` or `neoforge`. |
| `environment` | `value` is `client` or `server`. |
| `mod_loaded` | `mod` ID and optional `version` predicate. |
| `minecraft_version` | `version` predicate such as `>=1.21`. |
| `system_property` | JVM property `key` and exact string `value`. |
| `all_of`, `any_of` | Nested `conditions` array. |
| `not` | Nested `condition`. |

All loaders use the same version syntax. Separate comparisons with spaces to require every bound, e.g. `>=1.20.1 <1.21`. Use `1.21.x` for a prefix, `*` for any version, `^1.2.3` for at least that version within major 1, or `~1.2.3` within minor 1.2. Match nonnumeric versions such as `dev` by exact string.

First launch means the first successful rule processing for this installation, even with no rules. It does not wait for Minecraft to reach the title screen. Keep `config/conditional_mods/.initialized` out of distributed packs. Delete it to reset first launch. Changing profiles does not reset it.

## Custom types

Subscribe from a Preloading Tricks `PreloadingEntrypoint` before `SETUP_MODS`. Use a unique namespaced type. The registry can also parse nested conditions.

```java
ConditionalModsCallbacks.REGISTER_CONDITIONS.register(registry ->
    registry.register("example:client_first", (json, types) ->
        context -> context.firstLaunch() && context.environment().equals("client")));
```