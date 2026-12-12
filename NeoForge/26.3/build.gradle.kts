plugins { alias(libs.plugins.neoforge.moddev) }

java.toolchain.languageVersion = JavaLanguageVersion.of(25)

neoForge { version = libs.versions.neoforge.mc263.get() }
