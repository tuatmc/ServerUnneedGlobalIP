import net.fabricmc.loom.api.LoomGradleExtensionAPI
import org.gradle.util.GradleVersion

subprojects {
    // Only 1.21.1, which is obfuscated, uses fabric-loom-remap
    listOf("net.fabricmc.fabric-loom", "net.fabricmc.fabric-loom-remap").forEach {
        pluginManager.withPlugin(it) {
            the<LoomGradleExtensionAPI>().splitEnvironmentSourceSets()
            extra["clientSourceSet"] = the<SourceSetContainer>()["client"]
            apply(from = rootProject.file("gradle/mod.gradle.kts"))
            registerMod()
            includeLibraries()
            includeNightConfigLicense()
            fillModJson()
            if (isNewestVersion()) testSharedCode()
        }
    }
}

fun Project.registerMod() {
    val sourceSets = the<SourceSetContainer>()
    the<LoomGradleExtensionAPI>().mods.register("serverunneedglobalip") {
        sourceSet(sourceSets["main"])
        sourceSet(sourceSets["client"])
    }
}

fun Project.includeLibraries() {
    dependencies {
        listOf(rootProject.libs.jsch, rootProject.libs.night.config.core, rootProject.libs.night.config.toml).forEach {
            "implementation"(it)
            "include"(it)
        }
    }
}

fun Project.includeNightConfigLicense() {
    tasks.named<Jar>("jar") { from(rootProject.file("Fabric/licenses")) { into("licenses") } }
}

fun Project.fillModJson() {
    val minecraft = name
    val toolchain = the<JavaPluginExtension>().toolchain
    val minimumLoader = extra["minimumLoader"]
    tasks.named<ProcessResources>("processResources") {
        val properties =
            mapOf(
                "version" to project.version,
                "loader" to minimumLoader,
                // 1.21.x versions are incompatible even if only the last number differs
                "minecraft" to if (minecraft.startsWith("1.")) minecraft else "~$minecraft",
                "java" to toolchain.languageVersion.get(),
            )
        inputs.properties(properties)
        filesMatching("fabric.mod.json") { expand(properties) }
    }
}

fun Project.isNewestVersion() = name == parent!!.childProjects.keys.maxBy(GradleVersion::version)

/** Tests the shared code in only one version, so that the same tests do not run repeatedly. */
fun Project.testSharedCode() {
    the<SourceSetContainer>()["test"].java.srcDir(rootProject.file("Fabric/src/test/java"))
    dependencies {
        "testImplementation"(platform(rootProject.libs.junit.bom))
        "testImplementation"(rootProject.libs.junit.jupiter)
        "testRuntimeOnly"(rootProject.libs.junit.platform.launcher)
    }
    tasks.named<Test>("test") {
        useJUnitPlatform()
        systemProperty("junit.jupiter.execution.timeout.default", "5s")
        systemProperty("junit.jupiter.execution.timeout.thread.mode.default", "separate_thread")
    }
}
