plugins { alias(libs.plugins.fabric.loom) }

java.toolchain.languageVersion = JavaLanguageVersion.of(25)

dependencies {
    minecraft(libs.fabric.minecraft.mc2612)
    implementation(libs.fabric.loader.mc2612)
    implementation(libs.fabric.api.mc2612)
}
