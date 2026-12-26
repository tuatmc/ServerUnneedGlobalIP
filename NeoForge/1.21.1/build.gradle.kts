plugins { alias(libs.plugins.neoforge.moddev) }

java.toolchain.languageVersion = JavaLanguageVersion.of(21)

neoForge {
    enable {
        version = libs.versions.neoforge.mc1211.get()
        // Decompilation uses a lot of memory and can crash
        isDisableRecompilation = true
    }
}

// In development, NeoForge for 1.21.1 hides non-mod jars on the classpath from mods
dependencies {
    "additionalRuntimeClasspath"(project(":core:java21"))
    "additionalRuntimeClasspath"(libs.jsch)
}
