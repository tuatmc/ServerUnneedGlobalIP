plugins { alias(libs.plugins.neoforge.moddev) }

java.toolchain.languageVersion = JavaLanguageVersion.of(25)

neoForge {
    enable {
        version = libs.versions.neoforge.mc2612.get()
        // 逆コンパイルは多くのメモリを使い, 異常終了することがある
        isDisableRecompilation = true
    }
}
