# Native FreeRDP for DockLink

Source integration for [DockLink 04ffb7e](https://github.com/amorfati3272/docklink/commit/04ffb7e66bfd68dcdede1349b895cbc39a985a35). Tested for patch application against the five original files. No Android binaries are included. The Android build, signing, network login, graphics and input still need device testing.

## Apply locally

Use a clean copy at the revision above. From the project root, run these commands with the patch saved one directory above the checkout.

    git apply --check ../DockLink-FreeRDP.patch
    git apply ../DockLink-FreeRDP.patch

Alternatively copy the contents of overlay/ from the ZIP into that same revision, including the hidden .github directory. The overlay replaces five files in full. Use only one method. The ZIP does not include the rest of DockLink.

## Build on Linux x86-64

Use JDK 21, Git, Python 3, Perl, Make, a host C compiler, pkg-config, Ninja and the Android SDK command-line tools. Use a checkout path without spaces. Set ANDROID_HOME to the SDK directory and put sdkmanager on PATH. The first build needs internet access to fetch sources and Gradle dependencies.

    sdkmanager 'platforms;android-37' 'build-tools;37.0.0' 'ndk;29.0.14206865' 'cmake;4.1.2'
    export ANDROID_NDK="$ANDROID_HOME/ndk/29.0.14206865"
    bash tools/rdp/build.sh arm64-v8a

For an Intel emulator substitute x86_64. Each build selects one ABI and replaces only the helper's generated native library directory. The helper creates a development debug.keystore if absent. Keep your existing debug key for updates. A differently signed APK cannot upgrade an existing installation. Release signing is unchanged. Use a development device or emulator with no conflicting installation.

The optional workflow runs only by manual dispatch after you place it on the default branch of a repository you control. No GitHub changes or builds were made during preparation. It uses read-only repository permissions and publishes debug artifacts to that workflow run. A fresh hosted runner creates a new debug key. Use a private test repository if the outputs should stay private.

## Outputs after a successful build

- app/build/outputs/apk/debug/app-debug.apk is the debug application.
- core-remote/build/outputs/aar/core-remote-debug.aar contains DockLink's remote module and JNI binaries. It depends on core-foundation and other project dependencies. Do not add it back alongside the existing module.
- .gradle/docklink-rdp/jniLibs/ contains the selected architecture's shared libraries. Rebuild if this directory is cleared. Running ordinary Gradle alone does not download FreeRDP.

The script checks native dependencies and exported JNI names and then checks both archives for the generated libraries. Inspect any missing library before installing. The standalone [upstream Android CMake project](https://github.com/FreeRDP/FreeRDP/tree/e6bf43edd6922adcaf33fe6af553bf57d7b84900/client/Android/Studio/freeRDPCore/src/main/cpp) builds the native code. The temporary checkout is patched to join the session thread before freeing the context, fail on argument allocation failure and bound OpenSSL build parallelism. The Java wrapper preserves the upstream MPL header. Keep the corresponding sources, modifications and applicable dependency notices with any redistribution.

## Try a session

1. Enable Embedded FreeRDP in Hub add-ons. Select Windows RD, Embedded and the target route. Probe is only a network check.
2. Choose NLA or TLS. Auto uses NLA. Standard RDP is unavailable for embedded sessions. Enter credentials at Connect. The new dialog does not save the password. For a certificate warning, independently verify the displayed fingerprint with the server administrator before trusting it for this connection. Cancel if you cannot verify it. The export-only certificate preference does not control the embedded client.
3. Check that a wrong password never opens the desktop, then sign in with a valid account. Verify tap, drag, Unicode text and toolbar keys. Disconnect, reconnect, rotate and test a network interruption.
4. If native libraries are missing, the client should report an error instead of showing a connected desktop. Verify external app routing separately.

The initial implementation uses a fixed 1280 × 720 software desktop, single pointer, Unicode text and selected virtual keys. Local audio is muted. Host playback is available. Dynamic resolution, multi-monitor, GFX video codecs, clipboard, drive and microphone redirection and arbitrary controller events are not implemented in this embedded view. Other controls remain for exported commands. The native library is bundled at build time even if the app's feature toggle is off.

## Checks performed before delivery

The bridge compiled using Java 11 source and target settings against minimal Android stubs. All 23 native names matched the pinned C source. A JVM test exercised the missing-library error and blocked input while disconnected. The preparation script ran on the two pinned source files. Shell and YAML syntax were checked. Synthetic AAR and APK archives with mocked ELF tools exercised the packaging checks, including a missing-library failure. These checks do not exercise Android or a Windows server.
