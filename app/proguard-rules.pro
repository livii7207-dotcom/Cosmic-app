-keep class com.ais.vehiclediagnostics.data.** { *; }
-keep class com.ais.vehiclediagnostics.domain.model.** { *; }
-keepattributes Signature
-keepattributes *Annotation*
-dontwarn okhttp3.**
-dontwarn retrofit2.**

# Release-only crash guards: libraries reached by reflection/JNI/
# service discovery must survive R8 shrinking/obfuscation.
-keep class dagger.hilt.** { *; }
-keep class javax.inject.** { *; }
-keep class androidx.glance.** { *; }
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keep class com.google.ai.edge.litertlm.** { *; }
-keep class com.google.mlkit.** { *; }
-keep class com.google.firebase.components.** { *; }
-keep class androidx.camera.** { *; }
-keep class androidx.window.** { *; }
-keep class androidx.profileinstaller.** { *; }
-keep class androidx.startup.** { *; }
-keep class androidx.work.** { *; }
-keep class com.google.gson.** { *; }
-keepattributes InnerClasses,EnclosingMethod
-dontwarn com.google.ai.edge.litertlm.**
-dontwarn com.google.mlkit.**
