# Keep kotlinx.serialization serializers and data models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.genehub.app.data.api.**$$serializer { *; }
-keepclassmembers class com.genehub.app.data.api.** {
    *** Companion;
}
-keepclasseswithmembers class com.genehub.app.data.api.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# OkHttp optional deps
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
