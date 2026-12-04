# Echoes Companion v1.0.0

Initial release of **Echoes Companion**, the native Android client for the Echoes local-network continuity suite.

## What's Included

- **mDNS & TCP Server (`_echoes._tcp`, Port `49152`)**: `EchoesForegroundService` (`connectedDevice`) broadcasts `_echoes._tcp` via `NsdManager` and accepts newline-delimited JSON over a local TCP socket.
- **Notification Sync & Remote Dismissal**: `EchoesNotificationListener` forwards posted notifications (`notification`) to your Mac and handles `dismiss_notification` via `cancelNotification(key)`.
- **Call Continuity & Outbound Dialing**: `CallStateMonitor` emits `call_state` (`ringing`, `offhook`, `idle`) with `ContactsContract.PhoneLookup` caller resolution, and `OutboundDialer` places calls on the device SIM via `TelecomManager.placeCall()`.
- **Material 3 Expressive Dashboard**: Obsidian (`#0B0C0E`) dark UI with Connection Hero Card, interactive Permissions Readiness Card, 10-item Live Event Feed, and adaptive launcher icon.

## Installation

Download `app-debug.apk` from the release assets, install it on Android 10+ (API 29+), grant the four permissions in the **Permissions Readiness** card, and tap **Start**.
