import net.minecraftforge.gradle.ForgeGradleExtension
import net.minecraftforge.gradle.MinecraftExtensionForProject
import net.minecraftforge.gradle.shadow.net.minecraftforge.gradleutils.shared.ToolsExtension

val mixinConfigs = listOf("serverunneedglobalip.mixins.json", "serverunneedglobalip.client.mixins.json")

subprojects {
    pluginManager.withPlugin("net.minecraftforge.gradle") {
        extra["clientSourceSet"] = the<SourceSetContainer>()["main"]
        apply(from = rootProject.file("gradle/mod.gradle.kts"))
        addRepositories()
        addForge()
        includeJsch()
        launchOnProjectJava()
        registerRuns()
        enableMixins()
        fillModsToml()
    }
}

fun Project.addRepositories() {
    val minecraft = the<MinecraftExtensionForProject>()
    val forgeGradle = the<ForgeGradleExtension>()
    repositories {
        minecraft.mavenizer(this)
        maven(forgeGradle.forgeMaven)
        maven(forgeGradle.minecraftLibsMaven)
    }
}

fun Project.addForge() {
    val version = "${extra["minecraft"]}-${extra["loader"]}"
    val forge = the<MinecraftExtensionForProject>().dependency("net.minecraftforge:forge:$version")
    dependencies { "implementation"(forge) }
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
fun Project.launchOnProjectJava() {
    val launcher = the<JavaToolchainService>().launcherFor(the<JavaPluginExtension>().toolchain)
    the<ToolsExtension>().configure("slimelauncher") { javaLauncher = launcher }
}

fun Project.registerRuns() {
    the<MinecraftExtensionForProject>().runs {
        configureEach { args(mixinConfigs.map { "--mixin.config=$it" }) }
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
}

fun Project.fillModsToml() {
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
        filesMatching("META-INF/mods.toml") { expand(properties) }
        addMixinMinVersion()
    }
}

/**
 * Mixin on Forge reports an error if no version is specified. The shared files stay unchanged because they also go into
 * the jars of the other runtimes. Early Forge for 1.20.6 has a Mixin that does not know JAVA_21.
 */
fun ProcessResources.addMixinMinVersion() {
    val anchor = "\"required\": true,"
    val level = (project.findProperty("mixinLevel") ?: "JAVA_21") as String
    filesMatching("*.mixins.json") {
        filter { it.replace(anchor, "$anchor \"minVersion\": \"0.8\",").replace("JAVA_21", level) }
    }
    doLast {
        val output = (this as ProcessResources).destinationDir
        output.listFiles { file -> file.name.endsWith(".mixins.json") }!!.forEach {
            check("\"minVersion\"" in it.readText()) { "Could not add minVersion to ${it.name}: $anchor not found" }
        }
    }
}
