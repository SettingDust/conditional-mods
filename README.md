# Conditional Mods

[CurseForge](https://www.curseforge.com/minecraft/mc-mods/conditional-mods) · [Modrinth](https://modrinth.com/mod/conditional-mods) · [Apache License 2.0](LICENSE)

Conditional Mods lets you keep one `mods` folder for different setups. For example, you can turn off visual effects on a low-end PC or skip client-only mods on a dedicated server. Minecraft checks your rules at startup and leaves the mod files untouched.

## Client settings

Install [Fzzy Config](https://modrinth.com/mod/fzzy-config) on the client to edit the active profile. Open Conditional Mods in Mod Menu on Fabric or the Mods screen on Forge and NeoForge. Select a name suggested by the rules or type a custom one. Save and restart Minecraft to apply changes. The startup rules also work without the GUI.

Development mode defaults to `true`. Set `developmentMode` to `false` and restart to hide **Export rules**. Clicking the button queries the current loader for loaded mods and writes `config/conditional_mods/rules/side-rules.generated.json`. Mods absent from the running game are not exported. Dedicated servers disable client-only mods, and clients disable server-only mods. Edited exports are preserved.

Fabric reports the mod environment directly. Forge 1.20.1 only identifies `clientSideOnly = true`. NeoForge uses the loader’s existing annotation data and only exports a file when every declared mod has an entrypoint and all entrypoints agree on a single side. No mod JARs are opened by the exporter.

## Turn off visual effects with a profile

Open `config/conditional_mods/config.json` and set the active profile to `lite`. Create the file and its parent folders if needed.

```json
{"profile": "lite"}
```

Save the following as `config/conditional_mods/rules/visuals.json`. Replace `fancy_effects` and `extra_clouds` with the **mod IDs** from your mod list. Display names and JAR filenames won’t match.

```json
{
  "conditions": [
    {"type": "profile", "value": "lite"},
    {"type": "environment", "value": "client"}
  ],
  "disable": ["fancy_effects", "extra_clouds"]
}
```

Restart Minecraft. On a client using `lite`, look for `Disabled` followed by the mod IDs in the startup log. A dedicated server ignores this rule.

**To turn the mods back on**, change `lite` to `default` in `config.json` or remove the rule file, then restart. Check for other matching rules if a mod stays disabled.

## Write your own rules

Put `.json` files anywhere under `config/conditional_mods/rules/`, including subfolders. Each file can contain one rule or an array of rules.

- `conditions` accepts one condition or a list. Every condition in the list must match. An empty list `[]` always matches.
- `disable` accepts one mod ID or a list of IDs. Missing mods are ignored.
- All rules check the mod list as it was at startup. If one rule disables a mod, another rule can still match it with `mod_loaded`.
- An invalid rule stops processing before any mods are disabled. If startup fails, check the log for the offending file and make sure enabled mods still have their required dependencies.

For example, to skip a mod only on a dedicated server, use this rule with your own mod ID.

```json
{
  "conditions": {"type": "environment", "value": "server"},
  "disable": "example_mod"
}
```

## Available conditions

| Type | Fields |
| --- | --- |
| `first_launch` | Optional boolean `value`, default `true`. Set `false` for subsequent launches. |
| `profile` | Exact profile name in `value`. |
| `loader` | `value` is `fabric`, `forge` or `neoforge`. |
| `os` | Match the system running Minecraft with `windows`, `macos`, `linux` or `other`. For example, `{"type":"os","value":"macos"}` matches macOS. |
| `environment` | `value` is `client` or `server`. |
| `mod_loaded` | Set `mod` to a mod ID. Optionally limit `version` to a range such as `1.2.x`. |
| `minecraft_version` | Set `version` to a range such as `>=1.21`. |
| `opengl_version` | Check the client’s OpenGL context version, for example `{"type":"opengl_version","version":"<4.3"}`. |
| `system_property` | JVM property `key` and exact string `value`. |
| `all_of`, `any_of` | Put conditions in `conditions`. Require all of them with `all_of` or at least one with `any_of`. |
| `not` | Reverse the result of a single nested `condition`. |

To skip a mod that requires OpenGL 4.3 on older graphics drivers, use the following rule. Replace `example_mod` with its mod ID.

```json
{
  "conditions": {"type": "opengl_version", "version": "<4.3"},
  "disable": "example_mod"
}
```

Forge 1.20.1 and NeoForge 1.21.1 report the OpenGL version of their startup window. Fabric and NeoForge 26.x use a temporary hidden window on the first check. The result is cached for this launch. On dedicated servers or if detection fails, the condition returns `false` even for `<4.3`. Wrapping it in `not` reverses that result.

All loaders use the same version syntax. Separate comparisons with spaces to require every bound, e.g. `>=1.20.1 <1.21`. Use `1.21.x` for a prefix, `*` for any version, `^1.2.3` for at least that version within major 1, or `~1.2.3` within minor 1.2. Match nonnumeric versions such as `dev` by exact string.

## First launch in a modpack

Use `{"type": "first_launch"}` to match the first time Conditional Mods successfully processes rules, even if the rules folder is empty. This happens before Minecraft reaches the title screen.

**Exclude `config/conditional_mods/.initialized` from your modpack.** Each installation creates its own marker. Delete it to test first launch again. Switching profiles keeps the marker.

[Build instructions and custom conditions](DEVELOPING.md)