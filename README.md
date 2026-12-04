# Echoes Companion

Native Android companion app for the **Echoes** local-network continuity suite. Built with Kotlin, Jetpack Compose, and Material 3 (`1.5.0+`), Echoes Companion pairs directly with `echoes-mac` over your local Wi-Fi network without cloud relays or accounts.

## Features

- **Zero-Config Discovery**: Broadcasts `_echoes._tcp` on port `49152` via `NsdManager` inside a `connectedDevice` Foreground Service (`EchoesForegroundService`).
- **Live Notification Mirroring**: Captures posted notifications in `EchoesNotificationListener` and supports remote dismissal from your Mac via `cancelNotification(key)`.
- **Call Continuity & Outbound Dialing**: Streams cellular call state (`ringing`, `offhook`, `idle`) with `ContactsContract.PhoneLookup` caller resolution, and places outbound SIM calls from your Mac via `TelecomManager.placeCall()`.
- **Single-Screen Expressive Dashboard**:
  - **Connection Hero Card**: Displays mDNS broadcast status, local IPv4 + port `49152`, and connected Mac hostname.
  - **Permissions Readiness Card**: Live status checks and one-tap settings/permission launchers for Notification Access, Phone/Call State, Contacts, and Nearby Devices.
  - **Live Event Feed**: Scrollable feed of the last 10 synced notifications and call events.

## Protocol (`_echoes._tcp` • Port `49152`)

All messages are newline-delimited JSON (`\n`) over a local TCP socket.

### Android -> Mac

- **Notification Posted**
  ```json
  {"type":"notification","id":"...","app":"...","package":"...","title":"...","body":"...","timestamp":123456789}
  ```
- **Call State Changed**
  ```json
  {"type":"call_state","state":"ringing|offhook|idle","number":"...","contactName":"..."}
  ```

### Mac -> Android

- **Outbound Dial Request**
  ```json
  {"type":"dial_call","number":"+1234567890"}
  ```
- **Dismiss Notification**
  ```json
  {"type":"dismiss_notification","id":"..."}
  ```

## Project Structure

```text
app/src/main/java/com/echoes/companion/
├── MainActivity.kt
├── network/
│   ├── EchoesProtocol.kt
│   └── EchoesServerManager.kt
├── service/
│   ├── EchoesForegroundService.kt
│   ├── EchoesNotificationListener.kt
│   └── EchoesServiceBridge.kt
├── telecom/
│   ├── CallStateMonitor.kt
│   └── OutboundDialer.kt
└── ui/
    ├── EchoesDashboardScreen.kt
    └── theme/
        ├── Color.kt
        └── Theme.kt
```

## Building

Open the project in **Android Studio** (AGP `8.8.0+`, Compile SDK `35`, Min SDK `29`), or build from the command line with Gradle:

```bash
gradle assembleDebug
```

After installing, grant all four items in the **Permissions Readiness** card on the dashboard and tap **Start** to begin broadcasting `_echoes._tcp`.

## License

Licensed under the [GNU General Public License v3.0](LICENSE).
