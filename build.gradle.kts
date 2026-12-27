import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import org.gradle.util.GradleVersion

plugins {
    alias(libs.plugins.fabric.loom) apply false
    alias(libs.plugins.fabric.loom.remap) apply false
    alias(libs.plugins.forge.gradle) apply false
    alias(libs.plugins.forge.renamer) apply false
    alias(libs.plugins.neoforge.moddev) apply false
    alias(libs.plugins.shadow) apply false
    alias(libs.plugins.spotless) apply false
}

// Maven Central answers 429 when asked too much, so it is not asked for what it lacks. It has some net.fabricmc and
// net.neoforged libraries, which also come from the repositories of their projects, to leave out the whole groups
subprojects {
    repositories {
        mavenCentral {
            content {
                excludeGroupByRegex("(remapped\\.)?net\\.(fabricmc|minecraft|minecraftforge|neoforged)(\\..*)?")
                excludeGroupByRegex("loom|com\\.mojang|cpw\\.mods|de\\.oceanlabs\\.mcp")
                excludeGroupByRegex("com\\.paulscode|tv\\.twitch|lzma|oshi-project")
                excludeModule("com.ibm.icu", "icu4j-core-mojang")
                excludeVersion("java3d", "vecmath", "1.5.2")
                excludeVersionByRegex("net\\.jodah", "typetools", "0\\.8\\..*")
                excludeModule("org.spongepowered", "mixin")
                excludeVersionByRegex("org\\.lwjgl|com\\.google\\.jimfs", ".*", ".*-(mojang|fabric).*")
            }
        }
    }
}

// Configuring a version module triggers the Minecraft setup, so formatting and checks run in the parent modules
configure(childProjects.values) {
    apply(plugin = "checkstyle")
    apply(plugin = "com.diffplug.spotless")

    val sources = listOf("src/**/*.java", "*/src/**/*.java")

    // Targets files, not source sets, so that shared sources are not checked once for every module that reads them
    configure<CheckstyleExtension> {
        toolVersion = rootProject.libs.versions.checkstyle.get()
        maxWarnings = 0
        sourceSets = emptyList()
    }

    val checkstyle =
        tasks.register<Checkstyle>("checkstyle") {
            source(projectDir)
            include(sources)
            exclude("**/src/test/**")
            classpath = files()
        }

    tasks.named("check") { dependsOn(checkstyle) }

    configure<com.diffplug.gradle.spotless.SpotlessExtension> {
        java {
            target(sources)
            googleJavaFormat(rootProject.libs.versions.google.java.format.get()).aosp()
        }
    }
}

subprojects {
    pluginManager.withPlugin("java") {
        // Allows resolving the Minecraft dependencies that declare Java 25, even with release set to 21
        configure<JavaPluginExtension> { disableAutoTargetJvm() }

        tasks.withType<JavaCompile>().configureEach {
            options.encoding = "UTF-8"
            options.compilerArgs.addAll(listOf("-Xlint:all", "-Werror"))
        }
    }
}

// The scripts in gradle/ cannot see the classes of plugins, so this is here. gradle/mod.gradle.kts applies the plugin
subprojects { pluginManager.withPlugin("com.gradleup.shadow") { shade() } }

/** Library that Forge and NeoForge do not have. */
class Shaded(val name: String, val sourcePackage: String, val modules: List<Provider<*>>, val licenses: String)

val jsch = Shaded("jsch", "com.jcraft.jsch", listOf(libs.jsch), "licenses/jsch")
val nightConfig =
    Shaded(
        "nightconfig",
        "com.electronwill.nightconfig",
        listOf(libs.night.config.core, libs.night.config.toml),
        "Fabric/licenses/night-config",
    )

/**
 * Puts core/java8 and the libraries into the jar. The libraries move to a package of this mod, because two mods with the
 * same package conflict.
 */
fun Project.shade() {
    // Night Config of Forge for 1.13.2 is too old
    val gameHasNightConfig = !isBefore("1.14")
    val libraries = if (gameHasNightConfig) listOf(jsch) else listOf(jsch, nightConfig)
    // Forge before 1.17 cannot read classes for newer Java versions. Those for 1.17 know none after Java 17
    val newestJava = if (isBefore("1.17")) 8 else 16
    val versionFolder = Regex("META-INF/versions/(\\d+)(/.*)?")
    val embed =
        configurations.create("embed") {
            isCanBeConsumed = false
            isTransitive = false
        }
    dependencies {
        (libraries.flatMap { it.modules } + project(":core:java8")).forEach {
            "implementation"(it)
            embed(it)
        }
    }
    tasks.named<Jar>("jar") { enabled = false }
    tasks.named<ShadowJar>("shadowJar") {
        configurations = listOf(embed)
        archiveClassifier = ""
        addMultiReleaseAttribute = newestJava > 8
        exclude("META-INF/maven/**", "META-INF/LICENSE*", "**/OSGI-INF/**", "**/module-info.class")
        exclude { file -> versionFolder.matchEntire(file.path)?.let { it.groupValues[1].toInt() > newestJava } ?: false }
        libraries.forEach { relocate(it.sourcePackage, "dev.sugawa.serverunneedglobalip.library.${it.name}") }
        includeLicenses(libraries)
    }
}

/** Is the oldest Minecraft of the module older than the version? */
fun Project.isBefore(minecraft: String) = GradleVersion.version(name) < GradleVersion.version(minecraft)

/** core/java8 has its own notices, because the original ones are about unchanged libraries in jars of their own. */
fun ShadowJar.includeLicenses(libraries: List<Shaded>) {
    from(rootProject.file("LICENSE"))
    libraries.forEach {
        val folder = "licenses/${it.licenses.substringAfterLast("/")}"
        from(rootProject.file(it.licenses)) {
            exclude("NOTICE.txt")
            into(folder)
        }
        from(rootProject.file("core/java8/$folder")) { into(folder) }
    }
}
