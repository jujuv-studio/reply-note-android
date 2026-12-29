// 루트 빌드 스크립트 — 플러그인 버전만 고정합니다.
// 안정 조합: AGP 8.7.3 (Gradle 8.9+) / Kotlin 2.0.21 / compileSdk 35 / JDK 17
plugins {
    id("com.android.application") version "8.7.3" apply false
    id("com.android.library") version "8.7.3" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.serialization") version "2.0.21" apply false
}
