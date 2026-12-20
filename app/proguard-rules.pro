# DockLink R8 / ProGuard keep rules

# Preserve line numbers for readable stack traces
-keepattributes SourceFile,LineNumberTable

# Skip slow multi-pass whole-program optimization (keeps shrinking & obfuscation active)
# to prevent release AAB bundling timeouts with large dependencies (BouncyCastle, Compose Icons).
-dontoptimize

# Conscrypt (JNI-backed ADB TLS 1.3)
-keep class org.conscrypt.** { *; }
-dontwarn org.conscrypt.**

# Dynamic Feature Module providers loaded via Class.forName
-keep interface com.example.core.modules.MoonlightModuleContract { *; }
-keep interface com.example.core.modules.TailnetModuleContract { *; }
-keep class com.example.feature.moonlight.MoonlightDynamicProvider { *; }
-keep class com.example.feature.tailnet.TailnetDynamicProvider { *; }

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
