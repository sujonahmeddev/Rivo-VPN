# RIVO VPN ProGuard / R8 rules (release build currently runs with minify disabled;
# these rules are correct and ready if minification is enabled later.)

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
