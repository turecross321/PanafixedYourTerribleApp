<div align="center">
  <img src="assets/icon.png" width="96" height="96" alt="PanaFixed App Icon">
  <h1>PanaFixed</h1>
  <p><strong>A much faster, clearer replacement for the Panasonic Image App.</strong></p>
  <p>The official Panasonic Image App is notoriously slow, prone to freezes and disconnects, and leaves you guessing what it's doing. <strong>PanaFixed</strong> delivers <strong>full feature parity</strong> with a whole lot more speed, clear step-by-step status for every action, and built-in extras like <strong>on-device video trimming</strong> and <strong>target-size compression</strong>.</p>
</div>

---

## Why PanaFixed?

- **Way faster than the official app** — Keeps Bluetooth pre-warmed, skips redundant camera round-trips, caches media thumbnails & metadata, and streams full-speed transfers cleanly.
- **Always clear on what it's doing** — Step-by-step connection progress with live ETAs, real-time MB/s transfer speed and progress bars, signal quality indicators, and plain-English error messages (plus one-tap diagnostic log export if something goes wrong).
- **Full feature parity with Panasonic Image App** — Bluetooth wake & auto Wi-Fi handover, dual SD card browsing, RAW+JPEG transfers, Live View with touch autofocus, manual focus, full exposure controls, Bulb & video recording, GPS/clock sync, Bluetooth remote shutter, star ratings, protect, and delete.
- **Extra features the official app doesn't have** — Built-in **video trimming** before export, **target-size compression** (Discord 20 MB, Nitro 50 MB, Messenger 100 MB, or custom MB), background connecting & background transfers with notifications, and automatic camera power-off options.

---

## Features

- **One-Tap Bluetooth Wake & Wi-Fi Handover** — Wake a sleeping Lumix camera over Bluetooth Low Energy and automatically join its Wi-Fi network to browse and transfer media.
- **Dual SD Card Browser & RAW+JPEG Support** — Browse Slot 1, Slot 2, or both cards at once; inspect `.RW2` + `.JPG` pairs; star-rate, protect, or delete items on-camera; and download JPEG, RAW, or both.
- **Video Preview & On-Device Trimming** — Scrub through camera clips with audio, set exact in/out trim points, and export just the clip you want.
- **Target-Size Compression for Instant Sharing** — Built-in export presets for **Discord (< 20 MB)**, **Discord Nitro (< 50 MB)**, **Messenger (< 100 MB)**, custom MB limits, or **Original** untouched quality.
- **Live View & Remote Control** — Real-time viewfinder with tap-to-focus, manual focus stepping, exposure controls (Aperture, Shutter Speed, ISO, Photo Style), live histogram, stereo audio meters, Bulb mode, and video recording.
- **Background Connect & Transfers** — Switch apps or lock your screen while connecting or transferring large batches, with live notifications and optional auto-disconnect/power-off when finished.
- **Bluetooth Extras** — GPS & clock sync and quick Bluetooth remote shutter without even needing Wi-Fi.
- **English & Swedish + Dark/Light Themes** — Full localization in English and Swedish (`System`, `English`, `Svenska`) with Dark, Light, and System themes.
- **Built-in Demo Mode** — Try every screen and workflow without a physical camera by enabling **Demo Mode** in Settings.

---

## Supported Cameras & Testing Status

> **Testing status:** So far, PanaFixed has **only been tested on a Panasonic Lumix GH5 and on Android**. iOS and other compatible Lumix models are implemented using the shared Lumix protocol, but have not yet been tested on physical hardware — feedback and test reports are welcome!

Because PanaFixed speaks the standard Panasonic Lumix Bluetooth GATT & Wi-Fi (`cam.cgi` / UPnP) protocol, it should also work with other Lumix cameras that use the Panasonic Image App / Lumix Sync protocol:

- **Micro Four Thirds (Bluetooth wake + Wi-Fi):** Lumix GH5, GH5S, GH5 II, G9, G95 / G90, GX9, G100, GH6, G9 II
- **Micro Four Thirds (Wi-Fi / QR code):** Lumix GH4, G85 / G80, GX85 / GX80, GX8, G7
- **Full-Frame L-Mount & Compacts:** Lumix S1, S1R, S1H, S5, S5 II, LX100 II, TZ200 / ZS200, FZ1000 II

---

## Screenshots

| Home & Camera Status | Media Gallery (Dual SD) | Video Preview & Trim |
| :---: | :---: | :---: |
| <img src="assets/screenshots/home.png" width="230" alt="Home screen"> | <img src="assets/screenshots/gallery.png" width="230" alt="Media gallery"> | <img src="assets/screenshots/video-trim.png" width="230" alt="Video preview and trim"> |

| Target-Size Compression | Batch Transfers | Live View & Exposure HUD |
| :---: | :---: | :---: |
| <img src="assets/screenshots/compression.png" width="230" alt="Target-size compression presets"> | <img src="assets/screenshots/transfers.png" width="230" alt="Multiple files transferring"> | <img src="assets/screenshots/live-view.png" width="230" alt="Live View"> |

---

## Download & Install

Grab the latest build from [**GitHub Releases**](../../releases):

### Android (Android 11 / API 30+)
1. Download the `.apk` file from the latest release (`PanaFixed-*-android.apk` or `PanaFixed-*-android-debug.apk`).
2. Open the downloaded `.apk` on your phone and allow installation from your browser or file manager if prompted.

### iOS (iOS 15+, Unsigned IPA)
1. Download `PanaFixed-*-iOS-unsigned.ipa` from the latest release.
2. Sideload it onto your iPhone or iPad using [AltStore](https://altstore.io/), [SideStore](https://sidestore.io/), or TrollStore.

---

## Quick-Start Pairing

### Option 1: Bluetooth Wake + Auto Wi-Fi (Recommended)
1. On your Lumix camera, press **MENU/SET** → **Setup (Wrench)** → **Bluetooth** → set **Bluetooth** and **Remote Wakeup** to **ON**, then select **Bluetooth settings → Pairing**.
2. Open **PanaFixed** on your phone, tap **Pair by Bluetooth** (or open the in-app **First-time setup** walkthrough), and select your camera.
3. Confirm the pairing prompt on the camera LCD. Once paired, a single tap wakes the camera and joins its Wi-Fi automatically.

### Option 2: Wi-Fi / QR Code
1. On your camera, open **MENU/SET** → **Wi-Fi** → **Wi-Fi Function** → **New Connection** → **Remote Shooting & View**.
2. In **PanaFixed**, scan the QR code shown on the camera LCD (or connect to the camera's Wi-Fi network in your phone's settings and tap **Connect**).

> **Tip:** Want to explore the UI before pairing a camera? Open **Settings** (gear icon on the top right) and toggle **Demo Mode**.

---

<details>
<summary><strong>Technical Details, Architecture & Building from Source</strong></summary>

### Architecture & KMP Targets

PanaFixed is built with **Kotlin Multiplatform** and **Compose Multiplatform** (`composeApp/`), sharing UI, camera protocol, media indexing, transfer queue, and state management across platforms:

| Target | Entry Point | Notes |
|---|---|---|
| **Android** (`androidTarget`, JVM 17, minSdk 30, targetSdk 35, compileSdk 36) | `MainActivity.kt` | BLE GATT wake/handover, `WifiNetworkSpecifier` SoftAP binding, `CameraSessionForegroundService`, Media3 compression/trimming |
| **iOS** (`iosX64`, `iosArm64`, `iosSimulatorArm64`, iOS 15+) | `MainViewController.kt` + `iosApp/` | SwiftUI wrapper (`ContentView.swift`) hosting `MainViewControllerKt.MainViewController()`, packaged into `ComposeApp.xcframework` and an unsigned `.ipa` |
| **Desktop** (`jvm("desktop")`) | `Main.kt` | Compose Desktop app for local development, protocol testing, and Demo Mode |

### Lumix Protocol Notes

The shared protocol implementation in `composeApp/src/commonMain/kotlin/com/panafixed/gh5/protocol/` covers:
- **BLE GATT (`0x003A`)**: Manufacturer advertisement state decoding (awake, asleep, pairing, fast standby), client UUID registration, wake/Wi-Fi handover, encrypted SoftAP credential decoding, GPS & clock sync, and BLE remote shutter (`LumixBleProtocol.kt`).
- **Discovery & Control**: Multicast SSDP `MediaServer:1` discovery (`CameraDiscovery.kt`), UPnP `ContentDirectory:1` DIDL-Lite browsing with `RAW+JPEG` `.RW2`/`.JPG` pairing (`LumixXmlParsers.kt`), and prioritized `cam.cgi` command dispatching (`PriorityCgiDispatcher.kt`, `RealLumixCameraClient.kt`).
- **Live View & Streaming**: UDP Live View packet parsing with AF box, histogram, and stereo audio level extraction (`LumixUdpLiveViewParser.kt`) plus UDP video playback (`LumixUdpPlaybackParser.kt`).

### Repository Structure

```text
├── composeApp/           # Kotlin Multiplatform shared app, Android, Desktop, and iOS Kotlin code
├── iosApp/               # SwiftUI iOS host app, Info.plist, Assets.xcassets, and XcodeGen project.yml
├── assets/               # App icon and README screenshots
└── .github/workflows/    # CI (build.yml) and tagged Release (release.yml) workflows
```

### Building from Source

#### Prerequisites
- **JDK 17** (or JDK 21 with Gradle toolchain)
- **Android SDK** (platform 36 / build-tools for Android builds)
- **macOS + Xcode 15/16 + [XcodeGen](https://github.com/yonaskolb/XcodeGen)** (only for iOS `.ipa` / `XCFramework` builds)

#### Gradle Commands

```bash
# Run Android & Desktop unit tests
./gradlew :composeApp:testDebugUnitTest :composeApp:desktopTest

# Build Android Debug APK
./gradlew :composeApp:assembleDebug

# Build Android Release APK (unsigned unless signing properties/keystore are supplied)
./gradlew :composeApp:assembleRelease

# Run the Desktop Compose app
./gradlew :composeApp:run
```

#### iOS Build (macOS)

```bash
# Generate iosApp/iosApp.xcodeproj from iosApp/project.yml
cd iosApp && xcodegen generate && cd ..

# Build universal ComposeApp.xcframework
./gradlew :composeApp:assembleComposeAppReleaseXCFramework

# Build unsigned iOS app bundle & package .ipa
xcodebuild \
  -project iosApp/iosApp.xcodeproj \
  -scheme iosApp \
  -configuration Release \
  -sdk iphoneos \
  -destination 'generic/platform=iOS' \
  CODE_SIGNING_ALLOWED=NO \
  CODE_SIGNING_REQUIRED=NO \
  CODE_SIGN_IDENTITY="" \
  DEVELOPMENT_TEAM="" \
  -derivedDataPath build/ios \
  build

mkdir -p build/ipa/Payload
cp -R build/ios/Build/Products/Release-iphoneos/PanaFixed.app build/ipa/Payload/
(cd build/ipa && zip -r -y ../PanaFixed-iOS-unsigned.ipa Payload)
```

### Cutting a Release

Push a semantic version tag (`v*`, e.g., `git tag v0.1.0 && git push origin v0.1.0`) or run the **Release** workflow manually from GitHub Actions (`workflow_dispatch`).
- If repository secrets `ANDROID_KEYSTORE_BASE64`, `ANDROID_KEYSTORE_PASSWORD`, `ANDROID_KEY_ALIAS`, and `ANDROID_KEY_PASSWORD` are configured, the Android job signs the release APK automatically. Otherwise, it attaches both the installable debug APK and the unsigned release APK.
- The iOS job builds and attaches `PanaFixed-<version>-iOS-unsigned.ipa` and `ComposeApp-<version>-XCFramework.zip`.

### Contributing

1. Fork the repository and create a feature branch.
2. Run `./gradlew :composeApp:testDebugUnitTest :composeApp:desktopTest` before opening a pull request.
3. Keep changes focused and ensure CI passes on both Android/Desktop and iOS.

</details>
