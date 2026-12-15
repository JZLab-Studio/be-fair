# Release (PROD) keep rules. Log calls are stripped by proguard-android-optimize defaults only
# for android.util.Log when configured below.
-assumenosideeffects class android.util.Log {
    public static int v(...);
    public static int d(...);
    public static int i(...);
}

# kotlinx.serialization
-keepattributes *Annotation*, InnerClasses, Signature, RuntimeVisibleAnnotations
-dontnote kotlinx.serialization.**
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class dev.jakubzika.befair.**$$serializer { *; }
-keepclassmembers class dev.jakubzika.befair.** {
    *** Companion;
}
-keepclasseswithmembers class dev.jakubzika.befair.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Ktor (uses reflection-free APIs but references optional JVM-only classes)
-dontwarn io.ktor.**
-dontwarn org.slf4j.**
-dontwarn java.lang.management.**

# OkHttp / Okio optional dependencies
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**

# Room (generated code is kept via annotations / reflection-created database constructor)
-keep class * extends androidx.room.RoomDatabase { <init>(); }
-dontwarn androidx.room.paging.**

# Tink (EncryptedSharedPreferences) optional annotations
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn com.google.crypto.tink.**
