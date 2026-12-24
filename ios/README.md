# DockLink Companion 0.1.0

SwiftUI iPhone and iPad client for iOS 15+. Enable Web Hub in DockLink on Android. Use the URL and Access PIN shown there. HTTP is limited to private IPv4 and exposes credentials on the network. Prefer HTTPS through a trusted reverse proxy. The PIN stays in memory and disconnect clears it.

Refresh reads the current status. Android navigation, media and text require a configured target. Web Hub acceptance does not prove the target acted. Streaming, discovery and direct ADB are outside this first version.

## Build

Push changes under ios/ to the ios branch. Download DockLink-iOS15-unsigned from GitHub Actions after a successful run. The IPA requires signing before installation.

On macOS with Xcode and XcodeGen, run bash package.sh in ios/. For a signed device build, open the generated DockLink.xcodeproj, select your team under Signing & Capabilities, choose a unique bundle identifier if needed and run on the connected device. Keep signing files outside Git.
