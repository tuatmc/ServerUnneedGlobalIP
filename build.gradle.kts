plugins {
    alias(libs.plugins.fabric.loom) apply false
    alias(libs.plugins.fabric.loom.remap) apply false
    alias(libs.plugins.forge.gradle) apply false
    alias(libs.plugins.neoforge.moddev) apply false
    alias(libs.plugins.spotless) apply false
}

subprojects {
    apply(plugin = "checkstyle")
    apply(plugin = "com.diffplug.spotless")

    repositories { mavenCentral() }

    // 共有するソースを読み込むモジュールの数だけ検査しないように, ソースセットではなく自分のsrcを対象にする
    configure<CheckstyleExtension> {
        toolVersion = rootProject.libs.versions.checkstyle.get()
        maxWarnings = 0
        sourceSets = emptyList()
    }

    val checkstyle =
        tasks.register<Checkstyle>("checkstyle") {
            source("src")
            include("**/*.java")
            exclude("test/**")
            classpath = files()
        }

    tasks.named("check") { dependsOn(checkstyle) }

    configure<com.diffplug.gradle.spotless.SpotlessExtension> {
        java {
            target("src/**/*.java")
            googleJavaFormat(rootProject.libs.versions.google.java.format.get()).aosp()
        }
    }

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
