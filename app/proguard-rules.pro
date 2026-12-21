# Keep kotlinx.serialization serializers for polymorphic EffectConfig
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.artperture.app.model.**$$serializer { *; }
-keepclassmembers class com.artperture.app.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.artperture.app.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.artperture.app.io.UpdateChecker$**$$serializer { *; }
-keepclassmembers class com.artperture.app.io.UpdateChecker$** {
    *** Companion;
}
-keepclasseswithmembers class com.artperture.app.io.UpdateChecker$** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep MediaPipe Tasks Vision JNI classes & reflection entrypoints
-keep class com.google.mediapipe.** { *; }
-dontwarn com.google.mediapipe.**
-dontwarn com.google.protobuf.**
-dontwarn javax.annotation.**
-dontwarn javax.lang.model.**
