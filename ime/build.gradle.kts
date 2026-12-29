// [2단계 확장용 · 1단계 빌드 미포함] AI 키보드 IME 모듈
// 1단계 settings.gradle.kts 에서는 include(":ime")가 주석 처리되어 있습니다.
plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.jujuv.replynote.ime"
    compileSdk = 35

    defaultConfig {
        minSdk = 26
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    // 2단계에서 엔진·데이터를 공용 :core 모듈로 옮긴 뒤 아래를 활성화합니다.
    // implementation(project(":core"))
}
