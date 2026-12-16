import cloche.standard.*

plugins { id("cloche.standard") }

group = "settingdust.conditional_mods"
version = "0.1.0"
base { archivesName.set("conditional-mods") }

val preloadingTricksVersion = "3.8.1"

repositories {
    exclusiveContent {
        forRepository {
            maven("https://raw.githubusercontent.com/SettingDust/preloading-tricks/maven/") {
                // The published Gradle variants target Java 25 even for the Java 17 API.
                metadataSources {
                    mavenPom()
                    ignoreGradleMetadataRedirection()
                }
            }
        }
        filter { includeModule("settingdust.preloading_tricks", "PreloadingTricks") }
    }
}

tasks.withType<JavaCompile>().configureEach {
    options.release.set(21)
}

cloche {
    metadata {
        modId.set("conditional_mods")
        name.set("Conditional Mods")
        dependency {
            modId.set("preloading_tricks")
            version { start.set(preloadingTricksVersion) }
        }
    }

    singleTarget {
        fabric {
            minecraftVersion.set("1.21.1")
            loaderVersion.set("0.20.1")
            minecraftDefaults(project)
            mappings { official() }
            dependencies {
                modImplementation.add("settingdust.preloading_tricks:PreloadingTricks:$preloadingTricksVersion")
            }
            runs {
                client()
                server()
            }
        }
    }
}
