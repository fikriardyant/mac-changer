# Keep Kotlinx Serialization generated serializers for :core models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.fikriardyant.macchanger.core.**$$serializer { *; }
-keepclassmembers class com.fikriardyant.macchanger.core.** {
    *** Companion;
}
-keepclasseswithmembers class com.fikriardyant.macchanger.core.** {
    kotlinx.serialization.KSerializer serializer(...);
}
