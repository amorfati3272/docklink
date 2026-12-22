# Session and Connection

Staged from feature/session-connection at cd69ba4bc1b0cdeeaa107706900c198673999c42 against 9e63e5f5b16cccf4eba2baf9dddd93b4a7d83082. This folder is outside the Gradle modules. No active app behavior changes.

Session shows controller inputs and recent activity. Connection compares TCP connection times for saved Moonlight, VNC and RDP endpoints. The user can save a recommended route. TCP reachability does not verify a streaming session.

For future integration, copy the three files under this folder's app/ into the matching repository paths. From the repository root run `git apply --check experimental/session-connection/integration/HubScreen.patch` before applying that patch. Run RouteCheckTest and verify the Hub panels on Android. If the original branch has already been merged, skip these steps.
