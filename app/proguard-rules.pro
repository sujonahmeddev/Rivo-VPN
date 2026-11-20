# Rivo VPN ProGuard / R8 rules — release build runs R8 with these rules
# (isMinifyEnabled = true for release; debug is never minified).

# kotlinx.serialization DTOs
-keepattributes *Annotation*, InnerClasses
-keep,includedescriptorclasses class app.rivo.vpn.**$$serializer { *; }
-keepclassmembers class app.rivo.vpn.** { *** Companion; }
-keepclasseswithmembers class app.rivo.vpn.** { kotlinx.serialization.KSerializer serializer(...); }

# JSch keeps its cipher/algorithm lookup via reflection
-keep class com.jcraft.jsch.** { *; }
-dontwarn com.jcraft.jsch.**

# ZXing
-keep class com.google.zxing.** { *; }
-dontwarn com.google.zxing.**

# gomobile-bound Xray-core (libv2ray.aar): Go calls back into these Java
# classes by name through JNI — obfuscating them breaks the engine at runtime.
-keep class go.** { *; }
-keep class libv2ray.** { *; }
-dontwarn go.**
-dontwarn libv2ray.**

# Room database + generated implementations are looked up reflectively.
-keep class app.rivo.vpn.data.db.** { *; }
-keep class androidx.room.** { *; }
-dontwarn androidx.room.**

# Engines are referenced reflectively in diagnostics/status surfaces.
-keep class app.rivo.vpn.engine.** { *; }
