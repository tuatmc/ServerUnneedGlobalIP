plugins { alias(libs.plugins.neoforge.moddev) }

java.toolchain.languageVersion = JavaLanguageVersion.of(25)

neoForge {
    enable {
        version = libs.versions.neoforge.mc261.get()
        // Decompilation uses a lot of memory and can crash
        isDisableRecompilation = true
    }
}
