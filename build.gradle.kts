import cloche.standard.*
import java.io.DataInputStream
import java.util.jar.JarFile
import java.util.jar.JarInputStream
import earth.terrarium.cloche.api.attributes.MinecraftModLoader
import earth.terrarium.cloche.api.metadata.CommonMetadata
import earth.terrarium.cloche.api.target.MinecraftTarget
import earth.terrarium.cloche.api.target.FabricTarget
import earth.terrarium.cloche.api.target.NeoforgeTarget
import net.msrandom.minecraftcodev.runs.task.WriteClasspathFile

plugins { id("cloche.standard") }

group = "settingdust.conditional_mods"
version = "0.2.0"
base { archivesName.set("conditional-mods") }

val preloadingTricksVersion = "3.8.1"

repositories {
    maven("https://maven.fzzyhmstrs.me/") { content { includeGroup("me.fzzyhmstrs") } }
    maven("https://maven.terraformersmc.com/releases/") { content { includeModule("com.terraformersmc", "modmenu") } }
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

val sharedFiles = fileTree("src/main/java").matching { include("**/*.java") }.files.flatMap { file ->
    val type = file.relativeTo(project.file("src/main/java")).invariantSeparatorsPath.removeSuffix(".java")
    listOf("$type.class", "$type$*.class")
} + listOf(
    "META-INF/services/settingdust.preloading_tricks.api.PreloadingEntrypoint",
    "assets/conditional_mods/icon.png",
)

val tricks = "settingdust.preloading_tricks:PreloadingTricks:$preloadingTricksVersion"
val modMenu = multiversionDependencies.create("modmenu") {
    group = "com.terraformersmc"
    resolve(version = { _, mc ->
        when (mc) {
            "1.20.1" -> "7.2.2"
            "1.21.1" -> "11.0.5"
            "26.1.2" -> "18.0.2"
            "26.4" -> "22.0.0-rc.1"
            else -> error("Missing Mod Menu version for $mc")
        }
    })
}

val fzzy = multiversionDependencies.create("fzzy_config") {
    group = "me.fzzyhmstrs"
    resolve(version = { loader, mc ->
        val base = when (mc) {
            "1.20.1" -> mc
            "1.21.1" -> "1.21"
            "26.1.2" -> "26.1"
            else -> error("Missing Fzzy Config version for $mc")
        }
        "0.7.7+$base" + if (loader == MinecraftModLoader.fabric) "" else "+$loader"
    })
}

fun MinecraftTarget.clientConfig() {
    val config = fzzy.resolve(this, project).apply { isTransitive = false }
    dependencies {
        modCompileOnly.add(config)
        compileOnly("org.jetbrains.kotlin:kotlin-stdlib:2.3.0")
    }
    sourceSet.java.srcDir("src/clientShared/java")
    sourceSet.resources.srcDir("src/clientShared/resources")
}

fun MinecraftTarget.game(mc: String, loader: String, release: Int) {
    minecraftVersion.set(mc)
    loaderVersion.set(loader)
    mixinPreapplication.set(false)
    if (release < 25) mappings { official() }
    minecraftDefaults(project)
    tasks.named<JavaCompile>(sourceSet.compileJavaTaskName) { options.release.set(release) }
}

fun MinecraftTarget.platform(mc: String, loader: String, release: Int) {
    game(mc, loader, release)
    dependencies { modImplementation.add(tricks) }
}

val gameTestTricks = configurations.create("gameTestTricks") { isTransitive = false }
dependencies.add(gameTestTricks.name, tricks)

val fixtureMods = listOf("disabled", "control").map { role ->
    tasks.register<Jar>("gameTest${role.replaceFirstChar(Char::uppercase)}Mod") {
        archiveFileName.set("conditional_mods_$role.jar")
        destinationDirectory.set(layout.buildDirectory.dir("gametest-fixtures"))
        from("src/gametest/fixture") { expand("role" to role) }
    }
}

fun FabricTarget.fabricGame(mc: String, release: Int, api: String) {
    game(mc, "0.20.1", release)
    includedClient()
    fabricApi(project, "$api+$mc")
    val menu = modMenu.resolve(this, project).apply { isTransitive = false }
    dependencies { modRuntimeOnly.add(menu) }
}

fun MinecraftTarget.developmentWithGameTests(fixtures: String) {
    val fabric = this is FabricTarget
    val distribution = files(tasks.withType<Jar>().matching { it.name == "finalJar" }, gameTestTricks)
    val legacy = this is NeoforgeTarget && minecraftVersion.get() == "1.21.1"
    val testDir = layout.buildDirectory.dir("gametest-native/$featureName")
    val testId = "conditional_mods_test"
    val targetName = requireNotNull(featureName)
    test {
        val root = "src/gametest"
        sourceSet.java.srcDir("$root/shared/java")
        // Cloche also wires common:test into native test targets. Only compile the test mod here.
        tasks.named<JavaCompile>(sourceSet.compileJavaTaskName) {
            include("settingdust/conditional_mods_test/**")
        }
        if (fabric) {
            sourceSet.java.srcDir("$root/fabric/$fixtures/java")
            sourceSet.resources.srcDir("$root/fabric/common/resources")
            val feature = targetName.replaceFirstChar(Char::uppercase)
            configurations.named("mod${feature}TestImplementation") { extendsFrom(configurations.getByName("mod${feature}Implementation")) }
        } else {
            // The test mod supplies its own loader metadata, not the distribution identity.
            tasks.named("generate${targetName.replaceFirstChar(Char::uppercase)}TestModsToml") { enabled = false }
            val dir = if (fixtures == "neo") "$root/neo" else "$root/forge/$fixtures"
            sourceSet.java.srcDir("$dir/java")
            sourceSet.resources.srcDir("$dir/resources")
            if (fixtures != "neo") {
                tasks.named<ProcessResources>(sourceSet.processResourcesTaskName) {
                    from("$root/forge/empty.nbt") { into("data/$testId/" + if (legacy) "structure" else "structures") }
                }
            }
        }
    }
    developmentTarget(project)
    runs {
        if (fabric) client {
            val clientDir = layout.projectDirectory.dir("run/$targetName")
            workingDirectory.set(clientDir)
            jvmArguments.add(distribution.elements.map { "-Dfabric.addMods=${it.joinToString(File.pathSeparator) { file -> file.asFile.absolutePath }}" })
            runTask.configure {
                dependsOn(distribution)
                doFirst { clientDir.asFile.mkdirs() }
            }
        }
        test {
            workingDirectory.set(testDir)
            runTask.configure {
                dependsOn(fixtureMods)
                val rules = layout.projectDirectory.file("src/gametest/disable.json")
                inputs.file(rules)
                doFirst {
                    val dir = testDir.get().asFile
                    project.copy { from(fixtureMods); into(dir.resolve("mods")) }
                    project.copy {
                        from(rules)
                        into(dir.resolve("config/conditional_mods/rules"))
                        expand("loader" to if (fabric) "fabric" else if (fixtures == "forge") "forge" else "neoforge")
                    }
                }
            }
            if (fabric) {
                jvmArguments.add(testDir.map { "-Dfabric-api.gametest.report-file=${it.file("gametest-results.xml").asFile.absolutePath}" })
                jvmArguments.add(distribution.elements.map { "-Dfabric.addMods=${it.joinToString(File.pathSeparator) { file -> file.asFile.absolutePath }}" })
                runTask.configure {
                    dependsOn(distribution)
                    doFirst { testDir.get().asFile.mkdirs() }
                }
            } else {
                val testSource = project.sourceSets.getByName("${targetName}Test")
                val testOutput = files(testSource.output.classesDirs, testSource.output.resourcesDir)
                    .builtBy(testSource.classesTaskName)
                val folders = providers.provider { testOutput.files.joinToString(File.pathSeparator) { "$testId%%${it.absolutePath}" } }
                environment.put("MOD_CLASSES", folders)
                runTask.configure {
                    dependsOn(testOutput)
                    if (legacy) {
                        val metadata = layout.buildDirectory.dir("generated/metadata/$targetName")
                        doFirst { setClasspath(classpath.filter { !it.startsWith(metadata.get().asFile) }) }
                    }
                    doFirst { testDir.get().asFile.mkdirs() }
                }
                if (this@developmentWithGameTests is NeoforgeTarget && !legacy) {
                    arguments("--tests", "conditional_mods_test:disable_mod", "--report", "gametest-results.xml")
                } else {
                    val loader = if (legacy) "neoforge" else "forge"
                    jvmArguments("-D$loader.enabledGameTestNamespaces=conditional_mods_test")
                    if (!legacy) {
                        // Forge compares service JAR paths, not module names. Use the same
                        // transformed fmlloader in BOOT and on the test process classpath.
                        val original = tasks.named<WriteClasspathFile>("writeVersionForge201TestLegacyClasspath")
                        runTask.configure {
                            val template = layout.projectDirectory.file("src/gametest/forge/forge/empty.snbt")
                            inputs.file(template)
                            doFirst {
                                val file = testDir.get().file("gameteststructures/empty.snbt").asFile
                                file.parentFile.mkdirs()
                                template.asFile.copyTo(file, overwrite = true)
                            }
                        }
                        // Userdev searches paths by substring. Give client resources a name
                        // distinct from the patched forge-<version> game JAR.
                        val extra = tasks.register<Copy>("stageForgeGameTestClientExtra") {
                            from(original.map { it.classpath.filter { jar -> jar.name.endsWith("-client-extra.jar") } })
                            into(layout.buildDirectory.dir("gametest-fixtures/forge-resources"))
                            rename { "client-extra.jar" }
                        }
                        val aligned = tasks.register<WriteClasspathFile>("writeForgeGameTestBootstrapClasspath") {
                            classpath.from(original.map { writer -> writer.classpath.filter {
                                !it.name.startsWith("fmlloader-") && !it.name.endsWith("-client-extra.jar")
                            } })
                            dependsOn(extra)
                            classpath.from(layout.buildDirectory.file("gametest-fixtures/forge-resources/client-extra.jar"))
                            classpath.from(project.sourceSets.named("versionForge201Test").map { set ->
                                set.runtimeClasspath.filter { it.name.startsWith("fmlloader-") }
                            })
                            separator.set(original.flatMap { it.separator })
                            output.set(layout.buildDirectory.file("gametest-fixtures/forge-bootstrap-classpath.txt"))
                        }
                        prop("legacyClassPath.file", aligned.flatMap { it.output }.map { it.asFile.absolutePath })
                        runTask.configure { dependsOn(aligned) }
                    }
                }
                if (legacy) {
                    configurations.named("${targetName}TestLegacyClasspath") {
                        extendsFrom(configurations.getByName("${targetName}LegacyClasspath"))
                        attributes {
                            attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category::class.java, Category.LIBRARY))
                            attribute(Attribute.of("net.neoforged.distribution", String::class.java), "server")
                        }
                    }
                }
            }
        }
    }
    // Exercise the shipped combined artifact. There is deliberately no remapped dev publication.
    if (fabric) return
    if (this is NeoforgeTarget && minecraftVersion.get() == "1.21.1") {
        legacyClasspath.add(distribution)
    } else dependencies { modRuntimeOnly.add(distribution) }
}

cloche {
    metadata {
        modId.set("conditional_mods")
        name.set("Conditional Mods")
        license.set("Apache-2.0")
        description.set("Disables mods at startup based on configurable rules.")
        icon.set("assets/conditional_mods/icon.png")
    }

    common {
        tasks.named<JavaCompile>(sourceSet.compileJavaTaskName) { options.release.set(17) }
        dependencies {
            compileOnly(tricks)
            compileOnly("com.google.code.gson:gson:2.10")
        }
    }
    val fabricTarget = fabric("fabric") {
        platform("1.20.1", "0.20.1", 17)
        clientConfig()
        metadata {
            dependency { modId = "preloading_tricks" }
            entrypoint("client") { value = "settingdust.conditional_mods.client.ConditionalModsFabric" }
            custom("fzzy_config" to listOf("conditional_mods"))
            dependency { modId = "fzzy_config"; type = CommonMetadata.Dependency.Type.Recommended }
        }
        metadata.dependency {
            modId.set("minecraft")
            version { start.set("1.20.1") }
        }
        runs { client(); server() }
    }
    val fabricModern = fabric("fabricModern") {
        platform("26.1.2", "0.20.1", 25)
        clientConfig()
    }
    val forgeTarget = forge("forge") {
        platform("1.20.1", "47.4.29", 17)
        clientConfig()
        metadata.dependency { modId = "fzzy_config"; type = CommonMetadata.Dependency.Type.Recommended }
    }
    val neoTarget = neoforge("neoforge") {
        platform("1.21.1", "21.1.268", 21)
        clientConfig()
        sourceSet.java.srcDir("src/neoforgeShared/java")
        metadata.dependency { modId = "fzzy_config"; type = CommonMetadata.Dependency.Type.Recommended }
    }
    val modernTarget = neoforge("neoModern") {
        platform("26.1.2", "26.1.2.130", 25)
        clientConfig()
        metadata.dependency { modId = "fzzy_config"; type = CommonMetadata.Dependency.Type.Recommended }
        metadata.dependency { modId = "minecraft"; version { start.set("26.1.2") } }
        sourceSet.java.srcDir("src/neoforgeShared/java")
    }


    fabric("version:fabric:20.1") { fabricGame("1.20.1", 17, "0.92.13"); developmentWithGameTests("legacy") }
    fabric("version:fabric:21.1") { fabricGame("1.21.1", 21, "0.116.19"); developmentWithGameTests("legacy") }
    fabric("version:fabric:26.1") { fabricGame("26.1.2", 25, "0.155.4"); developmentWithGameTests("modern") }
    fabric("version:fabric:26.4") { fabricGame("26.4", 25, "0.169.2"); developmentWithGameTests("modern") }
    forge("version:forge:20.1") { game("1.20.1", "47.4.29", 17); developmentWithGameTests("forge") }
    neoforge("version:neoforge:21.1") { game("1.21.1", "21.1.268", 21); developmentWithGameTests("neoforge") }
    neoforge("version:neoforge:26.1") { game("26.1.2", "26.1.2.130", 25); developmentWithGameTests("neo") }
    neoforge("version:neoforge:26.4") { game("26.4", "26.4.0.0-beta", 25); developmentWithGameTests("neo") }

    // The version targets run the distribution and do not contribute to the common API.
    val rootCommon = commonTargets.getByName("common")
    targets.filter { it.name.startsWith("version:") }.forEach { it.dependsOn.remove(rootCommon) }

    packaging(dev = false) {
        val clientPath = "settingdust/conditional_mods/client/**"
        val modern = container("modernConfig", MinecraftModLoader.fabric) {
            embedTarget(fabricModern) { include(clientPath) }
            contents { relocate("settingdust.conditional_mods.client", "settingdust.conditional_mods.modern") }
        }
        val fabricPart = container("fabricBundle", MinecraftModLoader.fabric) {
            embedTarget(fabricTarget)
            embedShared("modernConfig", modern.release)
        }
        val modules = listOf(forgeTarget, neoTarget, modernTarget).associate { target ->
            val loader = if (target == forgeTarget) MinecraftModLoader.forge else MinecraftModLoader.neoforge
            target.name to container("${target.name}Config", loader) {
                embedTarget(target) {
                    include(clientPath, "settingdust/conditional_mods/export/**", "assets/**", "META-INF/*mods.toml")
                }
                // Keep FML game packages distinct from the parent service module.
                contents { relocate("settingdust.conditional_mods", "settingdust.conditional_mods.gui") }
            }
        }
        // A GAMELIBRARY manifest would load the Forge service a second time in the game layer.
        val forgePart = container("forgeBundle", MinecraftModLoader.forge) {
            embedTarget(forgeTarget) { exclude(clientPath, "assets/**", "META-INF/mods.toml") }
        }
        val neoPart = container("neoBundle", MinecraftModLoader.neoforge) {
            embedTarget(neoTarget) { exclude(clientPath, "assets/**", "META-INF/neoforge.mods.toml") }
            embedTarget(modernTarget) {
                exclude(sharedFiles + listOf(clientPath, "assets/**", "META-INF/neoforge.mods.toml",
                    "settingdust/conditional_mods/NeoForgeMetadata.class"))
            }
        }
        finalJar {
            parts(fabricPart, forgePart, neoPart)
            files { part -> if (part != fabricPart) exclude(sharedFiles) }
            contents {
                modules.forEach { (name, module) ->
                    from(module.release) { into("META-INF/conditional_mods"); rename { "$name.jar" } }
                }
            }
        }
    }
}

tasks.withType<Jar>().configureEach {
    if (name == "finalJar" || name == "finalSourcesJar") from("LICENSE")
}

// Resolve the GLFW API separately so it cannot upgrade Minecraft’s pinned LWJGL dependencies.
val glfwApi = configurations.create("glfwApi") {
    isTransitive = false
    attributes.attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_API))
}
dependencies { add(glfwApi.name, "org.lwjgl:lwjgl-glfw:3.3.3") }
tasks.withType<JavaCompile>().configureEach {
    if (!name.contains("Test")) classpath += glfwApi
}

// Keep JUnit and its standalone runtime dependencies out of Minecraft test classpaths.
val unitTestLibraries by configurations.creating
dependencies {
    unitTestLibraries(tricks)
    unitTestLibraries("com.google.code.gson:gson:2.10.1")
    unitTestLibraries("it.unimi.dsi:fastutil:8.5.12")
    unitTestLibraries("org.junit.jupiter:junit-jupiter:5.11.0")
    unitTestLibraries("org.apiguardian:apiguardian-api:1.1.2")
    unitTestLibraries("org.junit.platform:junit-platform-launcher:1.11.0")
}
sourceSets.test {
    compileClasspath += unitTestLibraries
    runtimeClasspath += unitTestLibraries
}

tasks.register("gameTest") {
    group = "verification"
    description = "Run the packaged mod on all supported GameTest baselines"
    dependsOn(tasks.matching { it.name.startsWith("runVersion") && it.name.endsWith("Test") })
}

tasks.withType<Test>().configureEach { useJUnitPlatform() }

val verifyDistribution by tasks.registering {
    group = "verification"
    inputs.files(tasks.withType<Jar>().matching { it.name == "finalJar" })
    doLast {
        JarFile(inputs.files.singleFile).use { jar ->
            val entries = jar.entries().asSequence().filterNot { it.isDirectory }.map { it.name }.toList()
            check(entries.distinct().size == entries.size) { "Duplicate entries in ${jar.name}" }
            val services = "META-INF/services/"
            val entry = jar.getJarEntry(services + "settingdust.preloading_tricks.api.PreloadingEntrypoint")
            check(jar.getInputStream(entry).bufferedReader().use { it.readText().trim() } ==
                "settingdust.conditional_mods.ConditionalMods")
            for (marker in listOf("cpw.mods.modlauncher.api.ITransformationService",
                "net.neoforged.neoforgespi.earlywindow.GraphicsBootstrapper",
                "net.neoforged.neoforgespi.EarlyBootstrapper")) {
                check(services + marker in entries) { "Missing service marker: $marker" }
            }
            val root = "settingdust/conditional_mods/"
            check(entries.none { it == "META-INF/mods.toml" || it == "META-INF/neoforge.mods.toml" })
            for (module in listOf("forge", "neoforge", "neoModern")) {
                val entry = requireNotNull(jar.getJarEntry("META-INF/conditional_mods/$module.jar"))
                val names = JarInputStream(jar.getInputStream(entry)).use { nested ->
                    generateSequence { nested.nextJarEntry }.map { it.name }.toSet()
                }
                val forge = module == "forge"
                check((if (forge) "META-INF/mods.toml" else "META-INF/neoforge.mods.toml") in names)
                val entrypoint = if (forge) "ConditionalModsForge" else "ConditionalModsNeoForge"
                for (name in listOf("client/$entrypoint", "client/ClientConfig", "export/SideRuleExporter")) {
                    check("${root}gui/$name.class" in names) { "Missing $name in $module" }
                }
                check(names.none { it.startsWith(services) })
            }
            val versions = mapOf("FabricPlatform" to 61, "ForgePlatform" to 61,
                "client/ClientConfig" to 61, "client/ConditionalModsFabric" to 61, "modern/ClientConfig" to 69,
                "NeoForgePlatform" to 65, "NeoForgeMetadata" to 65, "ModernNeoForgePlatform" to 69)
            for (type in versions.keys) check("$root$type.class" in entries) { "Missing $type" }
            for (path in entries.filter { it.startsWith(root) && it.endsWith(".class") }) {
                val type = path.removePrefix(root).removeSuffix(".class").substringBefore('$')
                val expected = versions[type] ?: 61
                val major = DataInputStream(jar.getInputStream(jar.getJarEntry(path))).use {
                    it.skipBytes(6)
                    it.readUnsignedShort()
                }
                check(major == expected) { "$path has class version $major, expected $expected" }
            }
        }
    }
}

tasks.named("check") { dependsOn(verifyDistribution) }
