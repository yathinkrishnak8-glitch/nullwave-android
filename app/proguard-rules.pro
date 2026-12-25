# Keep kotlinx.serialization models
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class dev.nullwave.app.data.model.**$$serializer { *; }
-keepclassmembers class dev.nullwave.app.data.model.** {
    *** Companion;
}

# Keep JNI native bridge methods
-keepclasseswithmembernames class dev.nullwave.app.data.engine.LlamaNativeBridge {
    native <methods>;
    void onNativeToken(java.lang.String);
}
