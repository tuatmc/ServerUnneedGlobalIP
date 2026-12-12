plugins { alias(libs.plugins.fabric.loom.remap) }

java.toolchain.languageVersion = JavaLanguageVersion.of(21)

dependencies {
    minecraft(libs.minecraft.mc1211)
    mappings(loom.officialMojangMappings())
    modImplementation(libs.fabric.loader.mc1211)
    modImplementation(libs.fabric.api.mc1211)
}
