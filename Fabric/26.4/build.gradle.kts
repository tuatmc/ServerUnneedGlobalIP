plugins { alias(libs.plugins.fabric.loom) }

java.toolchain.languageVersion = JavaLanguageVersion.of(25)

dependencies {
    minecraft(libs.fabric.minecraft.mc264)
    implementation(libs.fabric.loader.mc264)
    implementation(libs.fabric.api.mc264)
}
