import net.minecraftforge.gradle.ForgeGradleExtension
import net.minecraftforge.gradle.MavenizerInstance
import net.minecraftforge.gradle.MinecraftExtensionForProject
import net.minecraftforge.gradle.shadow.net.minecraftforge.gradleutils.shared.ToolsExtension
import net.minecraftforge.renamer.gradle.RenamerExtension
import org.gradle.util.GradleVersion

val mixinConfigs = listOf("serverunneedglobalip.mixins.json", "serverunneedglobalip.client.mixins.json")
val refmapName = "serverunneedglobalip.refmap.json"

subprojects {
    pluginManager.withPlugin("net.minecraftforge.gradle") {
        extra["clientSourceSet"] = the<SourceSetContainer>()["main"]
        apply(from = rootProject.file("gradle/mod.gradle.kts"))
        addRepositories()
        val forge = addForge()
        if (property("core") == "java8") supportOldForge(forge) else includeJsch()
        launchOnGameJava()
        registerRuns()
        if (hasMixins()) enableMixins()
        fillMetadata()
    }
}

/** Is the oldest Minecraft of the range older than the version? */
fun Project.isBefore(minecraft: String) = GradleVersion.version(name) < GradleVersion.version(minecraft)

/** Is the newest Minecraft of the range the version or newer? */
fun Project.reaches(minecraft: String): Boolean {
    val newest = (property("minecraftRange") as String).trim('[', ']').substringAfter(",")
    return GradleVersion.version(newest) >= GradleVersion.version(minecraft)
}

/** Does every Forge of the range ship Mixin? */
fun Project.hasMixins() = !isBefore("1.16.2")

fun Project.addRepositories() {
    val minecraft = the<MinecraftExtensionForProject>()
    val forgeGradle = the<ForgeGradleExtension>()
    repositories {
        minecraft.mavenizer(this)
        maven(forgeGradle.forgeMaven)
        maven(forgeGradle.minecraftLibsMaven)
    }
}

fun Project.addForge(): MavenizerInstance {
    val minecraft = the<MinecraftExtensionForProject>()
    if (property("core") == "java8") {
        val mappings = (findProperty("mappings") ?: "official:${extra["minecraft"]}") as String
        minecraft.mappings(mappings.substringBefore(":"), mappings.substringAfter(":"))
        minecraft.accessTransformers.from(accessTransformers())
    }
    val forge = minecraft.dependency("net.minecraftforge:forge:${forgeVersion()}")
    dependencies { "implementation"(forge) }
    return forge
}

/** Forge repeats the Minecraft version at the end for a few versions of Minecraft. */
fun Project.forgeVersion(): String {
    val minecraft = extra["minecraft"]
    val version = "$minecraft-${extra["loader"]}"
    return if (minecraft in listOf("1.7.10", "1.8.9", "1.9")) "$version-$minecraft" else version
}

/** Forge before 1.13 reads the file that the manifest names. */
fun Project.accessTransformerName() = if (isBefore("1.13")) "serverunneedglobalip_at.cfg" else "accesstransformer.cfg"

fun Project.accessTransformers() =
    the<SourceSetContainer>()["main"].resources.matching { include("META-INF/${accessTransformerName()}") }

/** Forge before 1.20.6 runs with other names than Mojang's, so the jar that the libraries were added to is renamed. */
fun Project.supportOldForge(forge: MavenizerInstance) {
    apply(plugin = "net.minecraftforge.renamer")
    val renamer = the<RenamerExtension>()
    val shadowJar = tasks.named<Jar>("shadowJar")
    val launcher = the<JavaToolchainService>().launcherFor(the<JavaPluginExtension>().toolchain)
    val finalJar = the<BasePluginExtension>().let { it.libsDirectory.file(it.archivesName.map { name -> "$name.jar" }) }
    if (hasMixins()) createRefmap(forge) else if (isBefore("1.13")) supportLegacyForge()

    shadowJar.configure { destinationDirectory = layout.buildDirectory.dir("tmp/shadowJar") }
    val renameJar =
        renamer.classes("renameJar", shadowJar) {
            if (hasMixins()) mappings(renamer.mixin.generatedMappings) else map.from(forge.toSrgFile)
            libraries.from(configurations["compileClasspath"])
            accessTransformers = true
            additionalArgs.add("--disable-abstract-param")
            // The default is Java 8, which may be missing
            javaLauncher = launcher
            output = finalJar
        }
    tasks.named("assemble") { dependsOn(renameJar) }
}

/** The mixins find their targets under the changed names through this file. */
fun Project.createRefmap(forge: MavenizerInstance) {
    val renamer = the<RenamerExtension>()
    dependencies { "annotationProcessor"("org.spongepowered:mixin:${rootProject.libs.versions.mixin.get()}:processor") }
    renamer.mappings(forge.toSrg)
    renamer.enableMixinRefmaps {
        mixinConfigs.forEach(::config)
        refMap = refmapName
        jar(tasks.named<Jar>("shadowJar"))
    }
    // The processor knows only the annotations of Mixin
    tasks.named<JavaCompile>("compileJava") { options.compilerArgs.add("-Xlint:-processing") }
}

/** Until 1.12.2, the ranges are in the @Mod annotation. Generates constants, so that they are declared only once. */
fun Project.supportLegacyForge() {
    tasks.named<Jar>("shadowJar") {
        manifest.attributes("FMLAT" to accessTransformerName())
        if (reaches("1.11")) addLowerCaseLanguageFiles()
    }
    val properties =
        mapOf(
            "version" to version,
            "minecraft" to property("minecraftRange"),
            "forge" to property("loaderRange"),
        )
    val generateDeclaration =
        tasks.register<Copy>("generateDeclaration") {
            from(rootProject.file("Forge/java8/declaration"))
            into(layout.buildDirectory.dir("generated/declaration"))
            expand(properties)
        }
    the<SourceSetContainer>()["main"].java.srcDir(generateDeclaration)
}

/** Minecraft 1.11 changed ja_JP.lang to ja_jp.lang. Only a jar can hold both on every file system. */
fun Jar.addLowerCaseLanguageFiles() {
    from(project.tasks.named("processResources")) {
        include("assets/*/lang/*.lang")
        rename { it.lowercase() }
        includeEmptyDirs = false
    }
}

/**
 * Embeds JSch by hand, because the Jar-in-Jar of ForgeGradle creates a jar with a different name and also leaves the
 * original jar without the embedded library.
 */
fun Project.includeJsch() {
    val embedJsch =
        configurations.create("embedJsch") {
            isCanBeConsumed = false
            isTransitive = false
        }
    dependencies {
        "implementation"(rootProject.libs.jsch)
        embedJsch(rootProject.libs.jsch)
    }
    val version = rootProject.libs.versions.jsch.get()
    tasks.named<Jar>("jar") {
        from(embedJsch) { into("META-INF/jarjar") }
        from(rootProject.file("Forge/jarjar/metadata.json")) {
            into("META-INF/jarjar")
            expand("version" to version)
        }
    }
}

/**
 * Passes the same Java as Minecraft, because ForgeGradle looks for Java 8 for its launch tool. Without this, the launch
 * tasks cannot be created where Java 8 is missing.
 */
fun Project.launchOnGameJava() {
    val gameJava = extra["gameJava"] as JavaLanguageVersion
    val launcher = the<JavaToolchainService>().launcherFor { languageVersion = gameJava }
    the<ToolsExtension>().configure("slimelauncher") { javaLauncher = launcher }
}

fun Project.registerRuns() {
    val launcher = "cpw.mods.bootstraplauncher/cpw.mods.bootstraplauncher"
    the<MinecraftExtensionForProject>().runs {
        if (hasMixins()) configureEach { args(mixinConfigs.map { "--mixin.config=$it" }) }
        if (property("core") == "java8") configureEach { extraLibraries(configurations["embed"]) }
        // The launch tool of ForgeGradle cannot see the class that it starts
        if (property("core") == "java8" && !isBefore("1.17")) configureEach { jvmArgs("--add-exports=$launcher=ALL-UNNAMED") }
        register("client")
        register("server") { args("--nogui") }
    }
    // Allows commands to be entered in the server console
    tasks.withType<JavaExec>().configureEach { standardInput = System.`in` }
}

/**
 * In the distributed jar, Mixin finds the configs through the manifest. In development, the launch arguments above pass
 * them.
 */
fun Project.enableMixins() {
    tasks.named<Jar>("jar") { manifest.attributes("MixinConfigs" to mixinConfigs.joinToString(",")) }
    tasks.named<ProcessResources>("processResources") {
        if (project.property("core") == "java8") addToMixinConfigs("refmap", refmapName) else addMixinMinVersion()
    }
}

/** Forge before 1.13 reads mcmod.info and other language files, the others mods.toml. */
fun Project.fillMetadata() {
    val loaderRange = property("loaderRange") as String
    val properties =
        mapOf(
            "version" to version,
            "minecraft" to property("minecraftRange"),
            "forge" to loaderRange,
            "loader" to loaderRange.drop(1).substringBefore("."),
        )
    tasks.named<ProcessResources>("processResources") {
        inputs.properties(properties)
        filesMatching(listOf("META-INF/mods.toml", "mcmod.info")) { expand(properties) }
        exclude(if (project.isBefore("1.13")) "META-INF/mods.toml" else "mcmod.info")
        if (project.isBefore("1.13")) convertLanguageFiles()
    }
}

/** Until 1.12.2, a line is key=value. The game keeps \n as it is, so the code must replace it. */
fun ProcessResources.convertLanguageFiles() {
    val item = Regex("""^\s*"(.+?)": "(.*)",?$""")
    filesMatching("assets/*/lang/*.json") {
        val (language, country) = sourceName.removeSuffix(".json").split("_")
        name = "${language}_${country.uppercase()}.lang"
        filter { line -> item.find(line)?.destructured?.let { (key, text) -> "$key=${text.replace("\\\"", "\"")}" } }
    }
}

/**
 * Mixin on Forge reports an error if no version is specified. The shared files stay unchanged because they also go into
 * the jars of the other runtimes. Early Forge for 1.20.6 has a Mixin that does not know JAVA_21.
 */
fun ProcessResources.addMixinMinVersion() {
    val level = (project.findProperty("mixinLevel") ?: "JAVA_21") as String
    addToMixinConfigs("minVersion", "0.8")
    filesMatching("*.mixins.json") { filter { it.replace("JAVA_21", level) } }
}

/** Adds what only Forge needs to the shared files. */
fun ProcessResources.addToMixinConfigs(key: String, value: String) {
    val anchor = "\"required\": true,"
    filesMatching("*.mixins.json") { filter { it.replace(anchor, "$anchor \"$key\": \"$value\",") } }
    doLast {
        val output = (this as ProcessResources).destinationDir
        output.listFiles { file -> file.name.endsWith(".mixins.json") }!!.forEach {
            check("\"$key\"" in it.readText()) { "Could not add $key to ${it.name}: $anchor not found" }
        }
    }
}
