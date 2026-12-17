import net.neoforged.moddevgradle.dsl.NeoForgeExtension

subprojects {
    pluginManager.withPlugin("net.neoforged.moddev") {
        apply(from = rootProject.file("gradle/mod.gradle.kts"))
        registerMod()
        includeJsch()
        registerRuns()
        fillModsToml()
    }
}

fun Project.registerMod() {
    val main = the<SourceSetContainer>()["main"]
    the<NeoForgeExtension>().mods.register("serverunneedglobalip") { sourceSet(main) }
}

fun Project.includeJsch() {
    dependencies {
        "implementation"(rootProject.libs.jsch)
        "jarJar"(rootProject.libs.jsch)
    }
}

fun Project.registerRuns() {
    the<NeoForgeExtension>().runs {
        register("client") { client() }
        register("server") {
            server()
            programArgument("--nogui")
        }
    }
    // サーバのコンソールでコマンドを入力できるようにする
    tasks.withType<JavaExec>().configureEach { standardInput = System.`in` }
}

fun Project.fillModsToml() {
    val minimumLoader = extra["minimumLoader"]
    tasks.named<ProcessResources>("processResources") {
        val properties =
            mapOf(
                "version" to project.version,
                "minecraft" to compatibleVersions(project.name),
                "neoforge" to minimumLoader,
            )
        inputs.properties(properties)
        filesMatching("META-INF/neoforge.mods.toml") { expand(properties) }
    }
}

/** Fabric用と同じ範囲を返す. 1.21.xは最後の数字が違うだけでも互換性がない. */
fun compatibleVersions(minecraft: String): String {
    if (minecraft.startsWith("1.")) return "[$minecraft]"
    val (year, drop) = minecraft.split(".").map(String::toInt)
    return "[$minecraft,$year.${drop + 1})"
}
