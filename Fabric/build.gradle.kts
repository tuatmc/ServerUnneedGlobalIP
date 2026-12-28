import net.fabricmc.loom.api.LoomGradleExtensionAPI
import org.gradle.util.GradleVersion

subprojects {
    // Obfuscated versions, which are those before 26.1, use fabric-loom-remap
    listOf("net.fabricmc.fabric-loom", "net.fabricmc.fabric-loom-remap").forEach {
        pluginManager.withPlugin(it) {
            extra["clientSourceSet"] = addClientSourceSet()
            apply(from = rootProject.file("gradle/mod.gradle.kts"))
            addFabric(remap = it.endsWith("remap"))
            registerMod()
            includeLibraries()
            includeNightConfigLicense()
            fillModJson()
            if (isNewestVersion()) testSharedCode()
        }
    }
}

/** Loom cannot separate the client from Minecraft before 1.18, so with core/java8 it belongs to the main source set. */
fun Project.addClientSourceSet(): SourceSet {
    if (property("core") == "java8") return the<SourceSetContainer>()["main"]
    the<LoomGradleExtensionAPI>().splitEnvironmentSourceSets()
    return the<SourceSetContainer>()["client"]
}

fun Project.addFabric(remap: Boolean) {
    val loader = "net.fabricmc:fabric-loader:${extra["loader"]}"
    val api = "net.fabricmc.fabric-api:fabric-api:${extra["fabricApi"]}"
    val minecraft = "com.mojang:minecraft:${extra["minecraft"]}"
    val loom = the<LoomGradleExtensionAPI>()
    dependencies {
        "minecraft"(minecraft)
        if (remap) "mappings"(loom.officialMojangMappings())
        listOf(loader, api).forEach { (if (remap) "modImplementation" else "implementation")(it) }
    }
}

fun Project.registerMod() {
    val sourceSets = setOf(the<SourceSetContainer>()["main"], extra["clientSourceSet"] as SourceSet)
    the<LoomGradleExtensionAPI>().mods.register("serverunneedglobalip") { sourceSets.forEach(::sourceSet) }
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
    val properties =
        mapOf(
            "version" to version,
            "minecraft" to fabricRange("minecraft"),
            "loader" to fabricRange("loader"),
            "fabricApi" to fabricRange("fabricApi"),
            "java" to extra["javaLevel"],
        )
    tasks.named<ProcessResources>("processResources") {
        inputs.properties(properties)
        filesMatching("fabric.mod.json") { expand(properties) }
    }
}

/** Writes the declared range in the form of Fabric. The trailing hyphen also excludes the snapshots of that version. */
fun Project.fabricRange(name: String): String {
    val range = property("${name}Range") as String
    val bounds = range.trim('[', ']', '(', ')').split(",")
    if (bounds.size == 1) return bounds.single()
    val (oldest, limit) = bounds
    return when {
        limit.isEmpty() -> ">=$oldest"
        range.endsWith("]") -> ">=$oldest <=$limit"
        else -> ">=$oldest <$limit-"
    }
}

/** Is this the newest module of its core? */
fun Project.isNewestVersion() =
    parent!!.childProjects.values.filter { it.property("core") == property("core") }.maxBy { GradleVersion.version(it.name) } == this

/** Tests the shared code in only one version, so that the same tests do not run repeatedly. */
fun Project.testSharedCode() {
    the<SourceSetContainer>()["test"].java.srcDir(rootProject.file("Fabric/${property("core")}/src/test/java"))
    // JUnit 6 needs Java 17, but core/java8 also compiles for older versions
    val junit = if (property("core") == "java8") rootProject.libs.junit.java8 else rootProject.libs.junit.bom
    dependencies {
        "testImplementation"(platform(junit))
        "testImplementation"(rootProject.libs.junit.jupiter)
        "testRuntimeOnly"(rootProject.libs.junit.platform.launcher)
    }
    tasks.named<Test>("test") {
        useJUnitPlatform()
        systemProperty("junit.jupiter.execution.timeout.default", "5s")
        systemProperty("junit.jupiter.execution.timeout.thread.mode.default", "separate_thread")
    }
}
