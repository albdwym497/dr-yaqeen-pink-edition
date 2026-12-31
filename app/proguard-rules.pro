# Preserve Kotlinx Serialization DTOs & Room Entities
-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.dryaqeen.app.**$$serializer { *; }
-keepclassmembers class com.dryaqeen.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.dryaqeen.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Preserve AndroidX Ink JNI classes
-keep class androidx.ink.** { *; }

# Preserve Retrofit & Gemini DTO classes under R8 release minification
-keep class com.dryaqeen.app.core.network.** { *; }
-keepclassmembers class com.dryaqeen.app.core.network.** { *; }

# Suppress optional warning noise from pdfbox-android
-dontwarn org.bouncycastle.**
-dontwarn org.apache.commons.logging.**
-dontwarn java.awt.**
-dontwarn javax.imageio.**
-dontwarn com.gemalto.jp2.JP2Decoder

# Strip verbose debug logs in release builds
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
}
