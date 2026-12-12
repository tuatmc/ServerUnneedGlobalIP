import net.neoforged.moddevgradle.dsl.NeoForgeExtension

subprojects {
    pluginManager.withPlugin("net.neoforged.moddev") {
        apply(from = rootProject.file("gradle/mod.gradle.kts"))
        registerMod()
        registerRuns()
        fillModsToml()
    }
}

fun Project.registerMod() {
    val main = the<SourceSetContainer>()["main"]
    the<NeoForgeExtension>().mods.register("serverunneedglobalip") { sourceSet(main) }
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
    val neoForge = the<NeoForgeExtension>()
    tasks.named<ProcessResources>("processResources") {
        val properties =
            mapOf(
                "version" to project.version,
                "minecraft" to compatibleVersions(project.name),
                "neoforge" to neoForge.version,
            )
        inputs.properties(properties)
        filesMatching("META-INF/neoforge.mods.toml") { expand(properties) }
    }
}

/** Fabricの~26.3と同じ範囲を返す. */
fun compatibleVersions(minecraft: String): String {
    val (year, drop) = minecraft.split(".").map(String::toInt)
    return "[$minecraft,$year.${drop + 1})"
}
