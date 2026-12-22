# DockLink Wear OS R8 / ProGuard keep rules

# Preserve line numbers for readable stack traces
-keepattributes SourceFile,LineNumberTable

# Skip slow multi-pass optimization to avoid release bundling timeouts
-dontoptimize

# Conscrypt (JNI-backed ADB TLS 1.3 via :core-foundation)
-keep class org.conscrypt.** { *; }
-dontwarn org.conscrypt.**

# Shizuku Binder IPC (transitive via :core-foundation)
-keep class rikka.shizuku.** { *; }
-keep interface moe.shizuku.** { *; }
-dontwarn rikka.shizuku.**
-dontwarn moe.shizuku.**

# OkHttp / Okio optional platform integrations
-dontwarn okhttp3.**
-dontwarn okio.**
-dontwarn javax.annotation.**
-dontwarn org.codehaus.mojo.animal_sniffer.IgnoreJRERequirement

# Wear OS entry points, Tile service, and Data Layer listener
-keep class com.example.wear.DockLinkWearApplication { *; }
-keep class com.example.wear.WearMainActivity { *; }
-keep class com.example.wear.DockLinkWatchTileService { *; }
-keep class com.example.core.link.transports.DockLinkWearableListenerService { *; }
