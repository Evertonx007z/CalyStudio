-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.caly.studio.core.model.**$$serializer { *; }
-keepclassmembers class com.caly.studio.core.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.caly.studio.core.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep class com.caly.studio.engine.nativecore.CalyNativeEngine { *; }
-keep class ai.onnxruntime.** { *; }
-dontwarn ai.onnxruntime.**
