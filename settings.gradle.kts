pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "reply-note-android"

// 1단계(민감 권한 0개 MVP)에는 앱 모듈만 포함합니다.
include(":app")

// [2단계 확장] AI 키보드 IME 모듈은 1단계 출시 빌드에서 제외합니다.
// 2단계에서 ime/ 모듈을 검토·빌드할 때 아래 주석을 해제하세요.
// include(":ime")
