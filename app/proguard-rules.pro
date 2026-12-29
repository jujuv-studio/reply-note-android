# 1단계는 릴리스 minify 비활성(isMinifyEnabled = false)이라 기본 규칙만 둡니다.
# 2단계에서 minify를 켤 때를 대비한 kotlinx.serialization 기본 keep 규칙:
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.jujuv.replynote.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.jujuv.replynote.data.** {
    kotlinx.serialization.KSerializer serializer(...);
}
