# Add project specific ProGuard / R8 rules here.
# Preserve line numbers for readable crash diagnostics.
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Kotlin Serialization (supabase-kt DTOs, navigation routes, broadcast payloads)
-keepattributes *Annotation*, InnerClasses, Signature
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keep,includedescriptorclasses class com.mzs.app.data.remote.dto.**$$serializer { *; }
-keepclassmembers class com.mzs.app.data.remote.dto.** {
    *** Companion;
}
-keep,includedescriptorclasses class com.mzs.app.ui.navigation.MzsRoute** { *; }

# supabase-kt
-keep class io.github.jan.supabase.** { *; }
-dontwarn io.github.jan.supabase.**

# Ktor / OkHttp
-keep class io.ktor.** { *; }
-dontwarn io.ktor.**
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn org.slf4j.**
-dontwarn javax.annotation.**

# LiveKit & WebRTC
-keep class io.livekit.android.** { *; }
-keep class org.webrtc.** { *; }
-keep class livekit.** { *; }
-dontwarn io.livekit.**
-dontwarn org.webrtc.**
-dontwarn com.twilio.audioswitch.**
-dontwarn livekit.org.jni_zero.JniZeroJni

# Media3 / ExoPlayer
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Firebase Messaging
-keep class com.google.firebase.messaging.** { *; }
-dontwarn com.google.firebase.**

# Hilt / Dagger
-keep class dagger.hilt.** { *; }
-keep class * extends dagger.hilt.android.internal.managers.ViewComponentManager$FragmentContextWrapper { *; }
