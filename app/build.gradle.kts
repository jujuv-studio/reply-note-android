plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("org.jetbrains.kotlin.plugin.serialization")
}

android {
    namespace = "com.jujuv.replynote"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.jujuv.replynote"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "1.0.0"

        // AI 캡처 판(📸 → Gemini Vision) 프록시 주소. (워커 기본 모델 gemini-3.5-flash-lite · 폴백 gemini-3.1-flash-lite)
        //  · 비어 있으면(기본 빌드): AI 버튼 숨김 · 네트워크 호출 0 → 오프라인 모드(120문구 + 온도 진단)로 동작
        //  · GitHub Actions에서는 저장소 변수(vars.AI_PROXY_BASE_URL) 또는 로컬 환경변수 AI_PROXY_BASE_URL 로 넣습니다.
        //  · API 키는 여기 넣지 않습니다. 키는 Cloudflare Worker(proxy/worker.js) 시크릿 GEMINI_API_KEY에만 보관.
        val aiProxyBaseUrl: String = (System.getenv("AI_PROXY_BASE_URL") ?: "").trim()
        buildConfigField("String", "AI_PROXY_BASE_URL", "\"$aiProxyBaseUrl\"")
    }

    // CI(GitHub Actions)에서 업로드 키를 secrets로 넣으면 그 키로 릴리스에 서명합니다.
    // 아무 비밀값도 없으면 디버그 키로 서명되어 테스트 설치·첫 업로드 확인용으로 쓸 수 있습니다.
    val releaseKeystorePath: String? = System.getenv("RELEASE_KEYSTORE_PATH")

    signingConfigs {
        if (!releaseKeystorePath.isNullOrBlank()) {
            create("release") {
                storeFile = file(releaseKeystorePath)
                storePassword = System.getenv("RELEASE_KEYSTORE_PASSWORD") ?: ""
                keyAlias = System.getenv("RELEASE_KEY_ALIAS") ?: ""
                keyPassword = System.getenv("RELEASE_KEY_PASSWORD") ?: ""
            }
        }
    }

    buildTypes {
        debug {
            isMinifyEnabled = false
        }
        release {
            isMinifyEnabled = false
            isShrinkResources = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    lint {
        abortOnError = false
        checkReleaseBuilds = false
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
}
