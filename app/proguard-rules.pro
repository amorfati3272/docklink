# DockLink R8 / ProGuard keep rules

# Preserve line numbers for readable stack traces
-keepattributes SourceFile,LineNumberTable

# Conscrypt & BouncyCastle (ADB TLS 1.3 + RSA keypair/certificate generation)
-keep class org.conscrypt.** { *; }
-dontwarn org.conscrypt.**
-keep class org.bouncycastle.** { *; }
-dontwarn org.bouncycastle.**

# Shizuku Binder IPC
-keep class rikka.shizuku.** { *; }
-keep interface moe.shizuku.** { *; }
-dontwarn rikka.shizuku.**
-dontwarn moe.shizuku.**

# OkHttp optional platform integrations
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement

# Wear Tiles / ProtoLayout & Play Services Nearby/Wearable
-keep class com.example.core.wear.DockLinkWatchTileService { *; }
-keep class com.example.core.link.transports.DockLinkWearableListenerService { *; }
-keep class com.example.core.system.DockLinkWidgetProvider { *; }
-keep class com.example.core.system.WakePcReceiver { *; }
-keep class com.example.core.webhub.DockHubForegroundService { *; }
