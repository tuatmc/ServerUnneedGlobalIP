plugins {
    alias(libs.plugins.fabric.loom) apply false
    alias(libs.plugins.fabric.loom.remap) apply false
    alias(libs.plugins.forge.gradle) apply false
    alias(libs.plugins.neoforge.moddev) apply false
    alias(libs.plugins.spotless) apply false
}

subprojects { repositories { mavenCentral() } }

// 各バージョンのモジュールを設定するとMinecraftの準備が走るので, 整形と検査は親のモジュールで行う
configure(childProjects.values) {
    apply(plugin = "checkstyle")
    apply(plugin = "com.diffplug.spotless")

    val sources = listOf("src/**/*.java", "*/src/**/*.java")

    // 共有するソースを読み込むモジュールの数だけ検査しないように, ソースセットではなくファイルを対象にする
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
        // releaseを21にしても, Java 25向けと宣言しているMinecraft側の依存を解決できるようにする
        configure<JavaPluginExtension> { disableAutoTargetJvm() }

        tasks.withType<JavaCompile>().configureEach {
            options.encoding = "UTF-8"
            options.release = 21
            options.compilerArgs.addAll(listOf("-Xlint:all", "-Werror"))
        }
    }
}
