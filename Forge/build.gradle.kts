import net.minecraftforge.gradle.ForgeGradleExtension
import net.minecraftforge.gradle.MinecraftExtensionForProject
import net.minecraftforge.gradle.shadow.net.minecraftforge.gradleutils.shared.ToolsExtension

val mixinConfigs = listOf("serverunneedglobalip.mixins.json", "serverunneedglobalip.client.mixins.json")

subprojects {
    pluginManager.withPlugin("net.minecraftforge.gradle") {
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
    val forge = the<MinecraftExtensionForProject>().dependency("net.minecraftforge:forge:$name-${forgeVersion()}")
    dependencies { "implementation"(forge) }
}

/** ForgeGradleのJar-in-Jarは別名のjarを作り, 同封していない元のjarも残すので, 自分で入れる. */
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

/** ForgeGradleは起動用のツールにJava 8を探すので, Minecraftと同じJavaを渡す. 渡さないとJava 8が無い環境で起動のタスクを作れない. */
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
    // サーバのコンソールでコマンドを入力できるようにする
    tasks.withType<JavaExec>().configureEach { standardInput = System.`in` }
}

/** 配布用のjarでは, Mixinがマニフェストから設定を見つける. 開発時は上の起動引数で渡す. */
fun Project.enableMixins() {
    tasks.named<Jar>("jar") { manifest.attributes("MixinConfigs" to mixinConfigs.joinToString(",")) }
}

fun Project.fillModsToml() {
    val minimumLoader = extra["minimumLoader"] as String
    tasks.named<ProcessResources>("processResources") {
        val properties =
            mapOf(
                "version" to project.version,
                "minecraft" to compatibleVersions(project.name),
                "forge" to minimumLoader,
                "loader" to minimumLoader.substringBefore("."),
            )
        inputs.properties(properties)
        filesMatching("META-INF/mods.toml") { expand(properties) }
        addMixinMinVersion()
    }
}

/** ForgeのMixinは, バージョンの指定が無いとエラーを出す. 共有のファイルは他のランタイムのjarに入るので変えない. */
fun ProcessResources.addMixinMinVersion() {
    val anchor = "\"required\": true,"
    filesMatching("*.mixins.json") { filter { it.replace(anchor, "$anchor \"minVersion\": \"0.8\",") } }
    doLast {
        val output = (this as ProcessResources).destinationDir
        output.listFiles { file -> file.name.endsWith(".mixins.json") }!!.forEach {
            check("\"minVersion\"" in it.readText()) { "Could not add minVersion to ${it.name}: $anchor not found" }
        }
    }
}

/** gradle/libs.versions.tomlの, このMinecraft用のForgeのバージョン. */
fun Project.forgeVersion(): String {
    val catalog = rootProject.the<VersionCatalogsExtension>().named("libs")
    return catalog.findVersion("forge-mc${name.replace(".", "")}").get().requiredVersion
}

/** NeoForge用と同じ範囲を返す. 1.21.xは最後の数字が違うだけでも互換性がない. */
fun compatibleVersions(minecraft: String): String {
    if (minecraft.startsWith("1.")) return "[$minecraft]"
    val (year, drop) = minecraft.split(".").map(String::toInt)
    return "[$minecraft,$year.${drop + 1})"
}
