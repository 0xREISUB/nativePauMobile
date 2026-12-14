plugins {
    id("com.android.application") version "9.1.1" apply false
    // AGP 9 Kotlin'i kendisi derliyor; bu satır sadece KGP sürümünü yükseltir.
    id("org.jetbrains.kotlin.android") version "2.4.20" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.20" apply false
}
